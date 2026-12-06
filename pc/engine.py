import cv2 as cv, numpy as np,json,math
from pathlib import Path
from hud_clock import HudClock
from match_coach import tips
from focus import Focus,NEAR
ROOT=Path(__file__).resolve().parent
roles=json.loads((ROOT/'coach_roles.json').read_text(encoding='utf8'))
clock=HudClock(ROOT/'hud_clock.npz')
def image(p):return cv.imdecode(np.fromfile(str(p),np.uint8),1)
anchors=[(image(ROOT/(k+'_anchor.png')),x,y) for k,x,y in [('close',786,47),('tab',784,154)]]
def norm(a):
 a=a.astype('f').ravel();a-=a.mean();return a/max(.001,np.linalg.norm(a))
refs=[norm(a) for a in np.fromfile(ROOT/'smite.bin',np.uint8).reshape(2,15,15,3)]
def board(im):
 s=cv.resize(im,(900,409))
 return all(norm(s[y:y+len(r),x:x+r.shape[1]])@norm(r)>.6 for r,x,y in anchors)
def readboard(im):
 a=cv.resize(im,(1100,500))[:,:,::-1]
 faces=[];hits=[]
 for i in range(5):
  y=126+i*68
  faces.append(norm(cv.resize(a[y:y+25,582:607],(15,15))))
  score=max(float(norm(a[j-7:j+8,k-7:k+8])@r) for j in [y-1,y,y+1,y+25,y+26,y+27] for k in (551,552,553) for r in refs)
  if score>.82:hits.append(i)
 return np.array(faces),hits[0] if len(hits)==1 else None
kernels=[]
for radius in range(11,16):
 t=np.arange(24)*np.pi/12;k=np.zeros((31,31),'f');k[15+np.rint(radius*np.sin(t)).astype(int),15+np.rint(radius*np.cos(t)).astype(int)]=1;kernels.append(k)
def circles(mask):
 a=mask.astype('f');score=np.maximum.reduce([cv.filter2D(a,-1,k) for k in kernels])
 y,x=np.where((score>18.5)&(score>=cv.dilate(score,np.ones((7,7),'B'))-.01)&(cv.blur(a,(11,11))<.73))
 result=[]
 for u,v in sorted(zip(x.tolist(),y.tolist()),key=lambda q:-score[q[1],q[0]]):
  if 15<=u<263 and 15<=v<267 and all(math.dist((u,v),m)>19 for m in result):result.append((u,v))
 return result
def marks(im):
 h,w=im.shape[:2];a=cv.resize(im[round(h*3/409):round(h*144/409),round(w*44/900):round(w*183/900)],(278,282))
 b,g,r=cv.split(a.astype('f'))
 return a,circles((b>=65)&(b-r>=27)&(g-r>=13)&(b>=g+4)),circles((r>=48)&(r>1.35*g+8)&(r>1.22*b+8))
def zone(q):
 x,y=q[0]/278,q[1]/282
 if y-x>.765:return '左下基地'
 if x-y>.765:return '右上基地'
 if abs(x+y-1)<.115:return '中路'
 if min(x,y)<.133 and x+y<1:return '上路'
 if max(x,y)>.867 and x+y>1:return '下路'
 return ('上半' if x+y<1 else '下半')+('河道' if abs(x-y)<.12 else '野區')
def tm(t):return '%02d:%02d'%divmod(int(t),60) if t is not None else '未同步'
def similar(row,history):
 cases=[]
 for item in history:
  if (row.get('session') and row['session']==item.get('session')) or not row['hero'] or item.get('outcome') not in ('有利','失利') or item['id']==row['id'] or item['hero']!=row['hero'] or item['phase']!=row['phase']:continue
  d=math.dist(row['features'],item['features'])
  if d<=1.6:cases.append((d,item))
 best=[];seen=set()
 for d,item in sorted(cases,key=lambda p:p[0]):
  key=item.get('session',item['id'])
  if key not in seen:best.append((d,item));seen.add(key)
  if len(best)==5:break
 if len(best)<3:return '相似戰例 '+str(len(best))+' 筆，累積至少 3 筆再比較。'
 return '相似戰例 %d 筆，其中 %d 筆標為失利。最近一筆：%s'%(len(best),sum(x['outcome']=='失利' for _,x in best),best[0][1]['id'])
class Engine:
 def __init__(self,hero='',foe='',side=0,due=0,focus=True):
  self.hero,self.foe,self.side,self.due=hero,foe,side,due
  self.prev=None;self.faces=None;self.jg=None;self.last=None;self.snap=[];self.track=None;self.prior=None
  # 聚焦模式：只看我的英雄。jgseen＝(看到時間, 位置, 前一個位置)
  self.use_focus=focus;self.focus=Focus(zone);self.jgseen=None
 def step(self,im,t):
  h,w=im.shape[:2]
  if abs(w/h-2.2)>.035:return None,'需使用 iQOO 橫向全畫面，請移除黑邊'
  if board(im):
   self.faces,self.jg=readboard(im);self.prev=None
   return None,'敵方重擊：'+('無法確認' if self.jg is None else '記分板第 %d 列'%(self.jg+1))
  game=clock.read(im)
  if game is not None and self.prior and abs(game-self.prior[0]-(t-self.prior[1]))>3:self.prior=(game,t);game=None
  elif game is not None:self.prior=(game,t)
  a,f,e=marks(im)
  threat=None
  if self.use_focus:
   jg=self.jgseen if self.jgseen and t-self.jgseen[0]<=15 else None
   threat=self.focus.update(e,f,a,t,jg,False,lambda p:'打野' if self.jg is not None and self.faces is not None and self.who(a,p)==self.jg else '')
  prev=self.prev;self.prev=(t,f,e)
  if not prev or t-prev[0]>5:return None,(threat.text if threat else '等待第二張畫面確認標記')
  def stable(now,old):return [p for p in now if any(math.dist(p,q)<37 for q in old)]
  f,e=stable(f,prev[1]),stable(e,prev[2])
  if len(f)>5 or len(e)>5 or not(f or e):return None,(threat.text if threat else '可見標記不足或異常，暫不判讀')
  found=None
  if self.jg is not None:
   for x,y in e:
    sims=np.max([self.faces@norm(a[j-7:j+8,i-7:i+8,::-1]) for j in range(y-1,y+2) for i in range(x-1,x+2)],axis=0)
    if sims[self.jg]>.69 and sims[self.jg]-np.delete(sims,self.jg).max()>.13:found=(x,y);break
  if found and self.track and t-self.track[0]<5 and math.dist(found,self.track[1])<38:
   self.last=(t,found);self.jgseen=(t,found,self.track[1])
  self.track=(t,found) if found else None
  left=(self.due or 360)-game if game is not None else -1
  pit=bool(self.side and 0<left<=60)
  me=self.focus.me if self.use_focus else None
  pitc=(89,90) if self.side==1 else (190,191)
  if me and pit and math.dist(me,pitc)>60:pit=False
  center=pitc if pit else me if me else max(e or f,key=lambda p:sum(math.dist(p,q)<60 for q in e+f))
  r=NEAR if me and center is me else 60
  count=lambda ps:sum(math.dist(center,p)<r for p in ps)
  us,them=count(f),count(e)
  if me:us=max(0,us-sum(math.dist(me,p)<=12 for p in f))
  area=('上坑' if self.side==1 else '下坑') if pit else zone(center)+('（我）' if me else '')
  self.snap=[s for s in self.snap if t-s[0]<=30]
  past=next((s for s in reversed(self.snap) if t-s[0]>=6 and t-s[0]<=12 and math.dist(s[1],center)<40),None)
  self.snap.append((t,center,us,them))
  change=(them-us)-(past[3]-past[2]) if past else 0
  phase='物件' if pit else '團戰' if us+them>=4 else '對線'
  snap='%s｜可見友 %d、敵 %d'%(area,us,them)
  if threat:snap=threat.text+'｜'+snap
  trend=('約 %d 秒前，附近友 %d、敵 %d。'%(t-past[0],past[2],past[3])) if past else '尚無同區較早取樣。'
  if pit:trend+=('手動龍坑' if self.due else '首龍估計')+'剩 %d 秒。'%left
  if self.last and t-self.last[0]<=18:trend+='打野最近在%s，距今 %d 秒。'%(zone(self.last[1]),t-self.last[0])
  if not them:reason='敵方未露面';advice='對照入口視野與邊線，看看當時能否等隊友一起探草。'
  elif not us:reason='支援未知';advice='附近沒讀到友方標記，可能是重疊或視野問題。請對照原圖確認支援距離。'
  elif change>=2:reason='支援差距轉差';advice='比較前後兩張圖。敵方增援或隊友離開後，原本的進場路線還有退路嗎？'
  elif them>us:reason='局部人少';advice='比較等支援與換邊推線的代價。回看第一個進場的人能否得到隊友支援。'
  elif us>them:reason='局部人多';advice='回看人數優勢是否轉成塔或物件。若追擊跨過無視野入口，檢查有沒有錯過轉線時機。'
  else:reason='人數接近';advice='回看第一輪控制交給誰、後排是否能跟上，並比較先消耗與直接接戰。'
  if pit:advice+=' 對照重擊是否可用，以及中路兵線誰先推完。'
  if threat and threat.level>=2:reason='突襲提醒';advice='當時提醒：'+threat.text+'。回看你是先退還是繼續留在原地，以及有沒有隊友能支援。'
  hero=tips([self.hero]+['']*4+[self.foe],self.hero,phase,roles)
  return dict(t=round(t,1),game=game,hero=self.hero,phase=phase,reason=reason,snap=snap,trend=trend,advice=advice,heroTip='\n'.join(hero),features=[us,them,min(2,max(-2,change))*.5,int(pit)],area=area,threat=threat.level if threat else 0),snap
 def who(self,a,p):
  x,y=p
  if x<10 or y<10 or x>=268 or y>=272:return -1
  sims=np.max([self.faces@norm(a[j-7:j+8,i-7:i+8,::-1]) for j in range(y-1,y+2) for i in range(x-1,x+2)],axis=0)
  top=int(np.argmax(sims))
  return top if sims[top]>.69 and sims[top]-np.delete(sims,top).max()>.13 else -1


