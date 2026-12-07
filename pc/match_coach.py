"""Desktop match notes driven by visible team portraits."""
import json
import tkinter as tk
from tkinter import ttk

PHASES = ('對線', '團戰', '物件')
THREATS = {
    '對線': [('布里茨','隔著己方小兵補刀。前排小兵快死時先側移，避免兵倒下後直接吃鉤。'),
           ('燼','看到第四發子彈時拉開距離，等他換彈再上前換血。'),
           ('蓋倫','他加速靠近時先拉開，等沉默打完再用關鍵技能。')],
    '團戰': [('阿卡莉','把控制留給她進場。她進煙霧時靠近隊友，避免獨自追進去。'),
           ('趙信','他開大招時，圈外輸出先轉向其他目標，等圓圈消失再集火。'),
           ('布里茨','開戰前先看他的鉤子；隊友被拉時，先確認能否安全反打。')],
    '物件': [('布里茨','進河道前先探草。走窄口時讓有視野的前排先過，避免被隔牆抓走。'),
           ('燼','他架槍時橫向移動；低血量隊友撤退時，健康的隊友可以幫忙擋子彈。'),
           ('阿卡莉','先看龍坑側後方的入口，留一個能回到隊友身邊的退路。')],
}
PERSONAL = {
    '好運姐': ('對手站在殘血小兵後方時，可用彈射同時補刀、消耗。','等隊友控住敵人，再從前排身後斜放彈幕；開大前先看側翼。','留彈幕封住敵方通往龍坑的窄口，讓隊友能繼續打物件。'),
    '墨菲特': ('先用護盾承受短換血，護盾破掉後往回拉。','開大前看隊友能否跟上；若刺客直奔後排，也可留大招保人。','與隊友一起控住入口，等敵人聚在窄道再出手。'),
    '薇可絲': ('留意恐懼是否準備好，再決定要用技能清兵還是防突進。','敵方刺客進場時，用帶恐懼的技能保住自己或射手。','在隊友有視野的一側消耗，先確認落點再跟進大招。'),
    '費德提克': ('從有視野的一側移動，避免在敵方控制技能前持續引導。','先確認落點沒有敵方視野，再從牆後以大招切入。','提前和輔助清掉入口視野，留在牆後等敵人集合。'),
    '巴德': ('站在能把敵人與牆或另一個目標連成一線的位置，再用控制技能。','用大招分隔敵方前後排；出手前留意隊友是否正在打同一個目標。','先布視野，再安排穿牆退路；大招落點要避開正要重擊的隊友。'),
}
ROLE = {
    'marksman': ('補刀後往己方兵線退一步，和輔助保持能互相支援的距離。','隔著己方前排打最近的安全目標；先確認刺客位置再向前。','從有視野的一側輸出，靠近能保護你的隊友。'),
    'mage': ('用技能補兵時留意敵人是否正等你交掉控制。','站在前排後方，保留能阻止突進的技能。','用遠程技能確認入口，替隊伍封住窄道。'),
    'tank': ('換血前看己方兵線和隊友距離。','進場前確認隊友能跟上；敵人繞後時優先保護輸出。','與隊友一起探入口，保持能撤回隊伍的距離。'),
    'support': ('和搭檔保持相近的前後位置，避免單人被集火。','視野不足時先跟住主要輸出，保留控制或保護技能。','和隊友一起補視野，避免單獨穿過未照亮的草叢。'),
    'assassin': ('保留一條撤退路線，再進行短換血。','等敵方控制交出，再從側翼接近後排。','先掌握側翼視野，找脫離隊伍的目標。'),
    'fighter': ('換血前先看小兵數量，避免在對方大兵線中久戰。','貼近側翼並留意後排，和隊友同時進場。','控住入口附近的位置，避免追擊時離開隊友。'),
}
GENERAL = ('先確認兵線和敵方位置，再決定是否換血。','先集合，從有視野的一側接近戰場。','先整理附近兵線，再與隊友一起進河道。')


def tips(team, hero, phase, roles):
    i = PHASES.index(phase)
    allies, enemies = team[:5], team[5:]
    lines = []
    if hero and hero in allies:
        role = next(iter(roles.get(hero, [])), '')
        lines.append(hero + '｜' + PERSONAL.get(hero, ROLE.get(role, GENERAL))[i])
    for foe, tip in THREATS[phase]:
        if foe in enemies:
            lines.append(foe + '｜' + tip)
    if not lines or (len(lines) == 1 and hero in allies):
        for foe in filter(None, enemies):
            if any(line.startswith(foe + '｜') for line in lines):
                continue
            role = next(iter(roles.get(foe, [])), '')
            counter = {'assassin':'留意側翼入口，和能提供控制的隊友同行。','tank':'先看前排位置，保留空間避免被強開。','mage':'避開窄道聚集，分散站位應對範圍技能。','marksman':'利用掩護接近，避免長時間站在普攻範圍。','support':'打輸出前留意他的保護或控制技能。','fighter':'維持退路，避免在狹窄處長時間纏鬥。'}.get(role)
            if counter:
                lines.append(foe+'｜'+counter)
                break
    return lines[:3] or ([GENERAL[i]] if any(team) else [])


class MatchCoach:
    def __init__(self, root, data):
        self.root = root
        self.roles = json.loads((data/'coach_roles.json').read_text(encoding='utf8'))
        self.window = None
        self.live = (None,)*10
        self.saved = None
        self.hero = tk.StringVar(root, '')
        self.phase = tk.StringVar(root, PHASES[0])

    def update(self, results):
        team = tuple(results.get(i,(None,0))[0] for i in range(1,11))
        if team != self.live:
            self.live = team
            self.render()

    def show(self):
        if self.window is not None:
            self.window.deiconify()
            self.window.lift()
            return
        w = self.window = tk.Toplevel(self.root)
        w.title('對局提示')
        w.attributes('-topmost',True)
        panel = ttk.Frame(w,padding=12)
        panel.pack(fill='both',expand=True)
        self.state = ttk.Label(panel)
        self.state.pack(anchor='w')
        self.roster = ttk.Label(panel,wraplength=380,justify='left')
        self.roster.pack(anchor='w',pady=(4,8))
        row=ttk.Frame(panel)
        row.pack(fill='x')
        ttk.Label(row,text='我的英雄').pack(side='left')
        self.pick = ttk.Combobox(row,textvariable=self.hero,state='readonly',width=13)
        self.pick.pack(side='left',padx=5)
        self.pick.bind('<<ComboboxSelected>>',lambda _:self.render())
        self.pin = ttk.Button(row,command=self.toggle_saved)
        self.pin.pack(side='right')
        row=ttk.Frame(panel)
        row.pack(fill='x',pady=7)
        for phase in PHASES:
            ttk.Radiobutton(row,text=phase,value=phase,variable=self.phase,command=self.render).pack(side='left',padx=5)
        self.notes=ttk.Label(panel,justify='left',wraplength=380,font=('Microsoft JhengHei UI',11))
        self.notes.pack(anchor='w',fill='x')
        w.protocol('WM_DELETE_WINDOW',w.withdraw)
        self.render()

    def toggle_saved(self):
        if self.saved is None:
            if not any(self.live):
                return
            self.saved=self.live
        else:
            self.saved=None
        self.render()

    def render(self):
        if self.window is None:
            return
        team=self.saved if self.saved is not None else self.live
        self.state.configure(text=('本局陣容已保留' if self.saved else '跟隨目前辨識') + f'　{sum(bool(n) for n in team)}/10')
        self.pin.configure(text='恢復即時辨識' if self.saved else '保留本局陣容', state='normal' if self.saved or any(team) else 'disabled')
        self.roster.configure(text='敵方　'+'、'.join(n or '？' for n in team[5:]))
        self.pick.configure(values=tuple(dict.fromkeys(filter(None,team[:5]))))
        if self.hero.get() not in team[:5]:
            self.hero.set('')
        lines=tips(team,self.hero.get(),self.phase.get(),self.roles)
        self.notes.configure(text='\n\n'.join(lines) if lines else '等待選角或記分板辨識。辨識後可保留本局陣容，進入遊戲後繼續查看。')
