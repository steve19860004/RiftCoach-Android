"""聚焦模式：只判斷「我的英雄」會不會被突襲（與手機版 3.3 的 Focus.java 同一套規則）。

座標都在 278 x 282 的小地圖上。
"""
import math
import numpy as np

NEAR, CLOSE = 85, 55
LANE_S, DIVE = 8.0, 40   # 在附近待超過 8 秒＝對線敵人，除非衝進 40 px 內才提醒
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
        self.me_at = self.prev_at = -1e9
        self.prev, self.older, self.gone = [], [], []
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
            self.prev_since = []
        me = self.locate(a, t)
        self.threat = None
        self.enemies = self.allies = 0
        if me is None or self.zone(me) in BASES:
            self.gone = []
            self._shift(red, t)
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

        def pick(th):
            nonlocal best
            if best is None or th.level > best.level:
                best = th

        # 規則 D：人數
        if self.enemies >= 2 and self.allies == 0:
            pick(Threat(3, 3, '附近敵 %d、友 0｜先退回塔下' % self.enemies, '附近敵人多，先退'))
        elif self.enemies > self.allies + 1:
            pick(Threat(2, 3, '附近敵 %d、友 %d｜敵多，往隊友靠' % (self.enemies, self.allies), '敵人比較多，往隊友靠'))

        # 規則 A：逼近（敵人自己在動，連續兩張都更靠近我）
        closest = None
        for p in red:
            d = dist(me, p)
            if d > NEAR or (lingering(p) and d > DIVE):
                continue
            p1 = unique_neighbor(p, self.prev)
            if p1 is None or unique_neighbor(p1, red) != p or dist(p, p1) < 3 or dist(me, p1) - d < 4:
                continue
            o = unique_neighbor(p1, self.older)
            if o is not None and dist(me, o) - dist(me, p1) >= 2 and (closest is None or d < dist(me, closest)):
                closest = p
        red_now = red_mask(a)
        if closest is None:   # 箭頭朝我：一張畫面就夠；有前一張時還要確定真的有靠近
            for p in red:
                d = dist(me, p)
                if d > NEAR or d < 16 or (lingering(p) and d > DIVE) or not facing(red_now, p, me):
                    continue
                p1 = unique_neighbor(p, self.prev)
                if p1 is not None and dist(me, p1) - d < 3:
                    continue
                if closest is None or d < dist(me, closest):
                    closest = p
        if closest is not None:
            near = dist(me, closest) <= CLOSE
            who = label(closest) or '敵人'
            pick(Threat(3 if near else 2, 0, direction(me, closest) + '方' + who + '接近' + ('｜很近，先退' if near else ''),
                        direction(me, closest) + '方有敵人接近'))

        # 規則 B：附近敵人消失
        for p1 in self.prev:
            d = dist(me, p1)
            if not 22 <= d <= NEAR + 20 or any(dist(p, p1) < 30 for p in red) or any(dist(g[0], p1) < 20 for g in self.gone):
                continue
            o = unique_neighbor(p1, self.older)
            toward = (o is not None and dist(me, o) - d >= 3) or (self.prev_red is not None and facing(self.prev_red, p1, me))
            jungler = bool(jg and self.prev_at - jg[0] <= 2.5 and dist(jg[1], p1) < 25)
            i = self.prev.index(p1)
            lane = i < len(self.prev_since) and self.prev_at - self.prev_since[i] >= LANE_S
            if lane and not toward and not jungler:
                continue   # 對線敵人退回去看不到，不算突襲
            self.gone.append((p1, t, toward and not lane, jungler, label(p1)))
        self.gone = [g for g in self.gone if t - g[1] <= 8 and not any(dist(p, g[0]) < 35 for p in red)]
        for at, since, toward, jungler, name in self.gone:
            who = '打野' if jungler else (name or '敵人')
            pick(Threat(min(3, (2 if toward else 1) + jungler), 1,
                        '%s在你%s方消失 %d 秒%s' % (who, direction(me, at), max(1, int(t - since)), '，正往你這邊' if toward else ''),
                        '打野在附近消失' if jungler else '附近敵人消失'))

        # 規則 C：打野動向
        if jg:
            age = t - jg[0]
            if 2 <= age <= 15 and dist(me, jg[1]) <= 120:
                dx, dy = (jg[1][0] - jg[2][0], jg[1][1] - jg[2][1]) if jg[2] else (0, 0)
                toward = dx * dx + dy * dy >= 16 and dx * (me[0] - jg[1][0]) + dy * (me[1] - jg[1][1]) > 0
                pick(Threat(2 if toward else 1, 2, '打野 %d 秒前在%s%s' % (age, self.zone(jg[1]), '，正往你這邊' if toward else '，離你不遠'),
                            '打野可能來抓你'))

        if best is not None and low and best.level < 3:
            best = Threat(best.level + 1, best.kind, '低血量｜' + best.text, best.voice)
        if best is not None and best.level >= 3 and t >= self.quiet[best.kind]:
            best.speak = True
            self.quiet[best.kind] = t + 6
        self.threat = best
        self._shift(red, t)
        self.prev_red = red_now
        return best

    def _shift(self, red, t):
        self.older, self.prev, self.prev_at = self.prev, list(red), t
        if len(self.since) != len(red):
            self.since = [t] * len(red)
        self.prev_since = self.since
