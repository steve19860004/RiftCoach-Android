"""PC 1.4 出裝建議：依敵方 5 人的陣容，建議防裝、重傷、穿甲與鞋子。

和手機版 Build.java（3.6）同一套規則。只看英雄，還不認裝備圖示。
"""

# 定位看起來像物理、實際主要是魔法傷害的英雄
AP = {"伊芙琳", "卡特蓮娜", "卡薩丁", "艾克", "黛安娜", "阿卡莉", "費德提克", "莉莉亞", "茂凱", "古拉格斯",
      "加里歐", "努努和威朗普", "阿姆姆", "瑟雷西", "辛吉德", "科加斯", "賽勒斯", "雷歐娜", "凱能", "墨菲特"}
# 定位看起來像法師、實際主要是物理傷害的英雄
AD = {"伊澤瑞爾", "剎雅", "史矛德", "杰西", "慨影", "鏡爪"}
# 回血或吸血很重，需要重傷
HEAL = {"索拉卡", "斯溫", "弗拉迪米爾", "沃維克", "蒙多醫生", "歐拉夫", "菲歐拉", "厄薩斯", "悠咪", "賽勒斯",
        "娜米", "達瑞斯", "伊瑞莉雅"}
# 強控開團（和手機版 Focus.ENGAGE 相同）
ENGAGE = {"布里茨", "瑟雷西", "納帝魯斯", "墨菲特", "阿璃", "亞歷斯塔", "派克", "趙信", "李星", "古拉格斯",
          "加里歐", "賽恩", "阿姆姆", "慎"}


def main_role(name, roles):
    return next(iter(roles.get(name) or []), "")


def damage(name, role):
    if name in AP:
        return "ap"
    if name in AD:
        return "ad"
    return {"mage": "ap", "support": "ap", "tank": "tank"}.get(role or "", "ad")


def advice(my_role, foes, roles):
    """my_role：我的主要定位（不明給空字串）；foes：敵方英雄名（空的跳過）；roles：英雄→定位清單。

    回傳最多 4 行建議；認出不到 3 人時回傳空清單。
    """
    ap = ad = tank = known = assassin = cc = 0
    heal = []
    for n in foes:
        if not n or n == "待確認":
            continue
        r = main_role(n, roles)
        known += 1
        if r == "tank":
            tank += 1
        kind = damage(n, r)
        if kind == "ap":
            ap += 1
        elif kind == "ad":
            ad += 1
        if r == "assassin":
            assassin += 1
        if n in ENGAGE:
            cc += 1
        if n in HEAL:
            heal.append(n)
    if known < 3:
        return []
    squishy = my_role in ("marksman", "mage", "support", "assassin")
    out = ["出裝｜對面主傷 AP %d、AD %d" % (ap, ad) + ("、坦 %d" % tank if tank else "")]
    if ap >= ad + 2:
        out.append("第 2～3 件先補魔抗，物防最後再補")
    elif ad >= ap + 2:
        out.append("第 2～3 件先補護甲，" + ("對面幾乎全物理，可以疊兩件" if ad >= 4 else "魔抗晚點再補"))
    else:
        out.append("傷害混合：先補對你威脅最大那一隻的防禦")
    if heal:
        out.append("重傷：對面有 " + "、".join(heal[:2]) + "，前 3 件內要有重傷")
    if tank >= 2 and my_role not in ("tank", "support"):
        out.append("對面 %d 坦：出穿甲／%%生命傷害，不要只堆爆擊" % tank)
    if cc >= 2:
        out.append("控制多（%d 隻）：鞋子選韌性，" % cc + ("考慮解控或金身類" if squishy else "站位別跟後排擠一起"))
    elif assassin >= 2 and squishy:
        out.append("刺客 %d 隻：第 3 件考慮金身／復活類保命裝" % assassin)
    return out[:4]


def voice(lines):
    """語音只唸重點：防裝方向＋重傷，不唸人數統計。"""
    return "。".join(l.replace("｜", "，") for l in lines[1:3])
