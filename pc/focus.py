"""聚焦模式：只判斷「我的英雄」會不會被突襲（與手機版 3.3 的 Focus.java 同一套規則）。

座標都在 278 x 282 的小地圖上。
"""
import math
import numpy as np

NEAR, CLOSE = 85, 55
LANE_S, DIVE = 8.0, 40   # 在附近待超過 8 秒＝對線敵人，除非衝進 40 px 內才提醒
FAR, FIGHT_R, FIGHT_MAX = 120, 28, 200   # 120 px 內朝我走就先報；開戰＝28 px 內有敵有友
WALK, MAX_SPEED = 6.5, 16.0              # 小地圖上走路約 6.5 px/秒，用來估算幾秒到
APPROACH, VANISH, JUNGLER, COUNT, FIGHT = range(5)
HOME = (26, 256)   # 我方基地（小地圖左下）
DIRS = ('右', '右下', '下', '左下', '左', '左上', '上', '右上')
BASES = ('左下基地', '右上基地')


def dist(a, b):
    return math.dist(a, b)


def direction(me, p):
    a = math.atan2(p[1] - me[1], p[0] - me[0])
    return DIRS[round(a / (math.pi / 4)) % 8]


def unique_neighbor(p, options):
    """35 px 內最近、而且明顯比第二近的那一點；否則 None。"""
    first = second = math.inf
    best = None
    for q in options:
        d = dist(p, q)
        if d < first:
            second, first, best = first, d, q
        else:
            second = min(second, d)
    return best if first <= 35 and second - first >= 8 else None


_ANG = np.arange(16) * np.pi / 8
# 2026-12-07 實機截圖量測：自己綠框半徑 11～14、敵方紅框 11～14，紅箭頭在框外 17～23。
_OFFSETS = [(np.rint(r * np.cos(_ANG)).astype(int), np.rint(r * np.sin(_ANG)).astype(int)) for r in range(10, 16)]
_ARROW = [(r, k) for r in range(17, 24) for k in range(72)]


def self_ring(a):
    """自己的頭像外圈是綠色框；回傳最完整的綠圈中心或 None。a 是 BGR 小地圖。"""
    b, g, r = (a[:, :, i].astype('f') for i in range(3))
    green = (g > 100) & (g > b * 1.5) & (g > r * 1.22)
    if green.sum() < 20:
        return None
    h, w = green.shape
    ys, xs = np.mgrid[16:h - 16:2, 16:w - 16:2]
    hits = np.zeros(ys.shape, int)
    for k in range(16):
        any_r = np.zeros(ys.shape, bool)
        for dx, dy in _OFFSETS:
            any_r |= green[ys + dy[k], xs + dx[k]]
        hits += any_r
    j, i = np.unravel_index(np.argmax(hits), hits.shape)
    return (int(xs[j, i]), int(ys[j, i])) if hits[j, i] >= 10 else None


def red_mask(a):
    b, g, r = (a[:, :, i].astype(int) for i in range(3))
    return (r >= 48) & (100 * r > 135 * g + 800) & (100 * r > 122 * b + 800)


def heading(red, p):
    """敵方紅框外的小紅箭頭＝他面向的方向（弧度，y 向下）；看不出來回傳 None。"""
    bins = [0] * 12
    total = 0
    h, w = red.shape
    for r, k in _ARROW:
        t = k * math.pi / 36
        x, y = round(p[0] + r * math.cos(t)), round(p[1] + r * math.sin(t))
        if 0 <= x < w and 0 <= y < h and red[y, x]:
            bins[k // 6] += 1
            total += 1
    if total > 40:
        return None
    best, s = max(((i, bins[i] + bins[(i + 1) % 12]) for i in range(12)), key=lambda q: q[1])
    if s < 8 or s < .7 * total:
        return None
    a, b = bins[best], bins[(best + 1) % 12]
    return ((best + .5) + b / (a + b)) * math.pi / 6


def facing(red, p, me):
    h = heading(red, p)
    if h is None:
        return False
    d = abs(math.atan2(me[1] - p[1], me[0] - p[0]) - h) % (2 * math.pi)
    return min(d, 2 * math.pi - d) <= math.radians(40)


def camera(a):
    """備用：鏡頭白框中心（沒拖動視角時就是自己的位置）。"""
    lo = a.min(axis=2).astype(int)
    hi = a.max(axis=2).astype(int)
    white = (lo >= 200) & (hi - lo <= 40)
    rows = np.where(white.sum(axis=1) >= 30)[0]
    cols = np.where(white.sum(axis=0) >= 20)[0]
    if not len(rows) or not len(cols):
        return None
    top, bottom, left, right = rows[0], rows[-1], cols[0], cols[-1]
    if not (40 <= right - left <= 150 and 30 <= bottom - top <= 130):
        return None
    return (int(left + right) // 2, int(top + bottom) // 2)


class Threat:
    def __init__(self, level, kind, text, voice):
        self.level, self.kind, self.text, self.voice, self.speak = level, kind, text, voice, False


class Focus:
    def __init__(self, zone):
        self.zone = zone          # engine.zone，回傳中文區域名
        self.reset()

    def reset(self):
        self.me = None
        self.me_at = self.prev_at = self.older_at = self.last_spoke = -1e9
        self.prev, self.older, self.gone = [], [], []
        self.prev_blue, self.older_blue = [], []
        self.fight_quiet, self.last_fight, self.fight_until = {}, None, -1e9
        self.rx = self.ry = 0.0
        self.since, self.prev_since = [], []
        self.quiet = [0.0] * 5
        self.prev_red = None
        self.threat = None
        self.enemies = self.allies = 0

    def locate(self, a, t):
        found = self_ring(a) or camera(a)
        if found:
            self.me, self.me_at = found, t
        elif t - self.me_at > 2.5:
            self.me = None
        return self.me

    def update(self, red, blue, a, t, jg=None, low=False, label=lambda p: ''):
        """red/blue：這一張的敵我頭像；jg：(看到時間, 位置, 前一個位置) 或 None；t 單位秒。"""
        if t - self.prev_at > 3.5:
            self.prev, self.older, self.gone = [], [], []
            self.prev_since, self.prev_blue, self.older_blue = [], [], []
        me = self.locate(a, t)
        self.threat = None
        self.enemies = self.allies = 0
        if me is None or self.zone(me) in BASES:
            self.gone = []
            self._shift(red, blue, t)
            return None
        self.enemies = sum(dist(me, p) <= NEAR for p in red)
        self.allies = sum(12 < dist(me, p) <= NEAR for p in blue)
        # 每個敵人在我附近待了多久（對線敵人會一直在）
        self.since = []
        for p in red:
            s0 = t
            if dist(me, p) <= NEAR + 20:
                p1 = unique_neighbor(p, self.prev)
                if p1 is not None:
                    i = self.prev.index(p1)
                    if i < len(self.prev_since):
                        s0 = self.prev_since[i]
            self.since.append(s0)

        def lingering(p):
            i = red.index(p)
            return i < len(self.since) and t - self.since[i] >= LANE_S

        best = None
        go, go_dir = self._route(me, red, blue, jg, t)
        back = '往%s退' % go if go else '先退'
        back_v = '往%s退' % go_dir if go_dir else '先退'

        def pick(th):
            nonlocal best
            if best is None or th.level > best.level:
                best = th

        # 規則 D：人數
        if self.enemies >= 2 and self.allies == 0:
            pick(Threat(3, COUNT, '附近敵 %d、友 0｜%s' % (self.enemies, back), '附近敵人多，' + back_v))
        elif self.enemies > self.allies + 1:
            pick(Threat(2, COUNT, '附近敵 %d、友 %d｜敵多，%s' % (self.enemies, self.allies, back), '敵人比較多，' + back_v))

        # 規則 A：逼近（敵人自己在動，連續兩張都更靠近我）；120 px 內就提早報，並估算幾秒會到
        closest, closest_eta, coming = None, math.inf, 0
        for p in red:
            d = dist(me, p)
            if d > FAR or (lingering(p) and d > DIVE):
                continue
            p1 = unique_neighbor(p, self.prev)
            if p1 is None or unique_neighbor(p1, red) != p or dist(p, p1) < 3 or dist(me, p1) - d < 4:
                continue
            o = unique_neighbor(p1, self.older)
            if o is None or dist(me, o) - dist(me, p1) < 2:
                continue
            v = min(MAX_SPEED, (dist(me, o) - d) / max(0.3, t - self.older_at))
            eta = max(0, d - 20) / max(1, v)
            coming += 1
            if eta < closest_eta:
                closest, closest_eta = p, eta
        red_now = red_mask(a)
        if closest is None:   # 箭頭朝我：一張畫面就夠；有前一張時還要確定真的有靠近
            for p in red:
                d = dist(me, p)
                if d > NEAR or d < 16 or (lingering(p) and d > DIVE) or not facing(red_now, p, me):
                    continue
                p1 = unique_neighbor(p, self.prev)
                if p1 is not None and dist(me, p1) - d < 3:
                    continue
                eta = max(0, d - 20) / WALK
                if eta < closest_eta:
                    closest, closest_eta = p, eta
        if closest is not None:
            d, eta = dist(me, closest), max(1, round(closest_eta))
            near = d <= CLOSE or closest_eta <= 3
            level = 3 if near else 2 if d <= NEAR or closest_eta <= 8 else 1
            who = label(closest) or '敵人'
            side = direction(me, closest)
            pick(Threat(level, APPROACH, side + '方' + who + '正過來' + ('｜很近，' + back if near else '｜約 %d 秒到，%s' % (eta, back)),
                        side + ('有人來' if who == '敵人' else who + '來了') + '，' + back_v))
        if coming >= 2 and (best is None or best.level < 3 or best.kind == COUNT):
            best = Threat(3, APPROACH, '%d 名敵人正往你這邊｜%s' % (coming, back), '多名敵人過來，' + back_v)

        # 規則 B：附近敵人消失
        for p1 in self.prev:
            d = dist(me, p1)
            if not 22 <= d <= FAR or any(dist(p, p1) < 30 for p in red) or any(dist(g[0], p1) < 20 for g in self.gone):
                continue
            o = unique_neighbor(p1, self.older)
            toward = (o is not None and dist(me, o) - d >= 3) or (self.prev_red is not None and facing(self.prev_red, p1, me))
            if d > NEAR + 20 and not toward:
                continue   # 遠的只管朝我走的
            jungler = bool(jg and self.prev_at - jg[0] <= 2.5 and dist(jg[1], p1) < 25)
            i = self.prev.index(p1)
            lane = i < len(self.prev_since) and self.prev_at - self.prev_since[i] >= LANE_S
            if lane and not toward and not jungler:
                continue   # 對線敵人退回去看不到，不算突襲
            vx = vy = 0.0
            if o is not None and self.prev_at > self.older_at:
                dt = self.prev_at - self.older_at
                vx, vy = (p1[0] - o[0]) / dt, (p1[1] - o[1]) / dt
                sp = math.hypot(vx, vy)
                if sp > MAX_SPEED:
                    vx, vy = vx * MAX_SPEED / sp, vy * MAX_SPEED / sp
            self.gone.append((p1, t, toward and not lane, jungler, label(p1), vx, vy, self.prev_at))
        self.gone = [g for g in self.gone if t - g[1] <= 8 and not any(dist(p, g[0]) < 35 for p in red)]
        for at, since, toward, jungler, name, vx, vy, seen in self.gone:
            who = '打野' if jungler else (name or '敵人')
            level = min(3, (2 if toward else 1) + jungler)
            guess = '，正往你這邊' if toward else ''
            if toward and (vx or vy):
                dt = min(6.0, t - seen)
                q = (min(277, max(0, at[0] + vx * dt)), min(281, max(0, at[1] + vy * dt)))
                d = dist(me, q)
                if d <= 30:
                    guess, level = '，可能已在你身邊草叢', 3
                else:
                    eta = round((d - 20) / max(WALK, math.hypot(vx, vy)))
                    guess = '，推估約 %d 秒到' % max(1, eta)
                    if eta <= 4:
                        level = 3
            if toward or level >= 2:
                guess += '｜' + back
            pick(Threat(level, VANISH, '%s在你%s方消失 %d 秒%s' % (who, direction(me, at), max(1, int(t - since)), guess),
                        '%s在%s消失%s' % ('打野' if jungler else '敵人', direction(me, at), '，' + back_v if toward else '')))

        # 規則 C：打野動向
        if jg:
            age = t - jg[0]
            if 2 <= age <= 15 and dist(me, jg[1]) <= 120:
                dx, dy = (jg[1][0] - jg[2][0], jg[1][1] - jg[2][1]) if jg[2] else (0, 0)
                toward = dx * dx + dy * dy >= 16 and dx * (me[0] - jg[1][0]) + dy * (me[1] - jg[1][1]) > 0
                pick(Threat(2 if toward else 1, JUNGLER, '打野 %d 秒前在%s%s' % (age, self.zone(jg[1]), '，正往你這邊｜' + back if toward else '，離你不遠'),
                            '打野往你這邊，' + back_v if toward else '打野在附近'))

        if best is not None and low and best.level < 3:
            best = Threat(best.level + 1, best.kind, '低血量｜' + best.text, best.voice)

        # 規則 E：隊友在別處開戰（自己身邊沒事時才報）
        fight = self._fight(red, blue, me, t)
        if fight is not None:
            self.last_fight, self.fight_until = fight, t + 8
        elif self.last_fight is not None and t < self.fight_until:
            fight = Threat(self.last_fight.level, FIGHT, self.last_fight.text, self.last_fight.voice)
        if fight is not None and (best is None or best.level < 2):
            best = fight

        # 語音：等級 3 每類 6 秒一次；等級 2 每類 10 秒一次；任兩句至少隔 2.5 秒
        if best is not None and t - self.last_spoke >= 2.5:
            say = best.level >= 2 if best.kind == FIGHT else (best.level >= 3 or (best.level == 2 and best.kind != COUNT))
            if say and t >= self.quiet[best.kind]:
                best.speak = True
                self.quiet[best.kind] = t + (6 if best.level >= 3 else 10)
                self.last_spoke = t
        self.threat = best
        self._shift(red, blue, t)
        self.prev_red = red_now
        return best

    def _shift(self, red, blue, t):
        self.older, self.prev, self.older_at, self.prev_at = self.prev, list(red), self.prev_at, t
        self.older_blue, self.prev_blue = self.prev_blue, list(blue)
        if len(self.since) != len(red):
            self.since = [t] * len(red)
        self.prev_since = self.since

    def _fight(self, red, blue, me, t):
        """隊友交戰：同一團（28 px 內）有敵有友、共 3 人以上，而且剛有人加入或已經 5 人以上。"""
        def near(ps, c, r, skip=None):
            return sum(1 for q in ps if not (skip and dist(q, skip) <= 12) and dist(q, c) <= r)
        best = None
        for seed in red:
            if dist(me, seed) <= NEAR:
                continue
            e, f = near(red, seed, FIGHT_R), near(blue, seed, FIGHT_R, me)
            if e >= 1 and f >= 1 and e + f >= 3 and (best is None or e + f > best[1] + best[2]):
                best = (seed, e, f)
        if best is None:
            return None
        c, e, f = best
        d = dist(me, c)
        if d > FIGHT_MAX:
            return None
        before = near(self.older, c, FIGHT_R + 6) + near(self.older_blue, c, FIGHT_R + 6, me)
        if before >= e + f and e + f < 5:
            return None
        place = self.zone(c)
        if t < self.fight_quiet.get(place, -1e9):
            return None
        self.fight_quiet[place] = t + 25
        way, eta = direction(me, c), max(1, round(d / WALK))
        advice = '可以去支援' if f >= e else '敵多，別單獨進場' if e > f + 1 else '靠過去先看'
        move = '（離你約 %d 秒）' % eta if e > f + 1 else '，往%s走約 %d 秒' % (way, eta)
        short = '可以支援，往%s走' % way if f >= e else '敵人多，別單獨去' if e > f + 1 else '往%s靠過去看' % way
        return Threat(2 if e + f >= 4 else 1, FIGHT, '%s開戰：友 %d、敵 %d｜%s%s' % (place, f, e, advice, move),
                      place + '開戰，' + short)

    def _route(self, me, red, blue, jg, t):
        """撤退方向：遠離威脅、偏向我方基地，有隊友在那個方向時往隊友靠。回傳（說法, 方向）。"""
        foes = [p for p in red if dist(me, p) <= FAR] + [g[0] for g in self.gone]
        if jg and t - jg[0] <= 15:
            foes.append(jg[1])
        ax = ay = 0.0
        for p in foes:
            d = max(8.0, dist(me, p))
            if d <= FAR + 20:
                ax += (me[0] - p[0]) / (d * d)
                ay += (me[1] - p[1]) / (d * d)
        hx, hy = HOME[0] - me[0], HOME[1] - me[1]
        hd = math.hypot(hx, hy)
        hx, hy = (hx / hd, hy / hd) if hd > 1 else (0.0, 0.0)
        an = math.hypot(ax, ay)
        if an == 0:
            if hd <= 1:
                return '', ''
            rx, ry = hx, hy
        else:
            rx, ry = ax / an + .6 * hx, ay / an + .6 * hy
            r = math.hypot(rx, ry)
            if r < .2:
                rx, ry, r = -ay / an, ax / an, 1.0
            rx, ry = rx / r, ry / r
        self.rx, self.ry = rx, ry
        ally = None
        for b in blue:
            d = dist(me, b)
            if 12 < d <= 110 and ((b[0] - me[0]) * rx + (b[1] - me[1]) * ry) / d > .5 and (ally is None or d < dist(me, ally)):
                ally = b
        way = direction(me, (me[0] + rx * 40, me[1] + ry * 40))
        return way + ('隊友那邊' if ally else '塔下' if rx * hx + ry * hy > .7 else ''), way
