import sys,math;sys.path.insert(0,sys.argv[1])
import numpy as np
from focus import Focus,self_ring,camera,direction
def zone(q):
 x,y=q[0]/278,q[1]/282
 if y-x>.765:return '左下基地'
 if x-y>.765:return '右上基地'
 return '中路'
def ring(cx,cy):
 a=np.zeros((282,278,3),np.uint8)
 for i in range(720):
  t=i*math.pi/360;a[round(cy+14*math.sin(t)),round(cx+14*math.cos(t))]=(0x41,0xee,0x23)
 return a
m=self_ring(ring(120,150));assert m and abs(m[0]-120)<=2 and abs(m[1]-150)<=2,m
assert self_ring(np.zeros((282,278,3),np.uint8)) is None
a=np.zeros((282,278,3),np.uint8);a[80,60:151]=255;a[150,60:151]=255;a[80:151,60]=255;a[80:151,150]=255
assert camera(a)==(105,115),camera(a)
assert direction((100,100),(140,100))=='右' and direction((100,100),(70,70))=='左上'
f=Focus(zone);a=ring(120,150)
assert f.update([(190,150)],[],a,1.0) is None
assert f.update([(180,150)],[],a,1.7) is None
t=f.update([(165,150)],[],a,2.4);assert t and t.kind==0 and t.level==3 and t.speak and t.text.startswith('右方'),t and t.text
t=f.update([(150,150)],[],a,3.1);assert t and not t.speak
f=Focus(zone);t=f.update([(160,140),(150,180)],[],a,1);assert t.level==3 and t.kind==3
f=Focus(zone);t=f.update([(160,140),(150,180)],[(120,150),(100,130),(90,170)],a,1);assert t is None and f.allies==2
f=Focus(zone);f.update([(220,150)],[],a,1.0);f.update([(212,150)],[],a,1.7);t=f.update([],[],a,2.4)
assert t.kind==1 and t.level==2 and '推估約' in t.text and t.speak,t.text
now=3.1
while now<=10.1:assert f.update([],[],a,now);now+=.7
assert f.update([],[],a,10.8) is None
f=Focus(zone);t=f.update([],[],a,6,jg=(2,(70,108),(60,100)));assert t.kind==2 and t.level==2 and '正往你這邊' in t.text,t.text
t=Focus(zone).update([],[],a,6,jg=(2,(70,108),(60,100)),low=True);assert t.level==3 and t.text.startswith('低血量')
f=Focus(zone);assert f.update([(160,140),(150,180)],[],np.zeros((282,278,3),np.uint8),1) is None
assert Focus(zone).update([(40,230)],[],ring(25,258),1) is None
from focus import heading,facing,red_mask
def enemy(a,cx,cy,ang):
 for i in range(360):
  t=i*math.pi/180;a[round(cy+12*math.sin(t)),round(cx+12*math.cos(t))]=(0x30,0x30,0xe0)
 for r in range(15,22):
  for w in range(-2,3):
   t=ang+w*(21-r)*0.02;a[round(cy+r*math.sin(t)),round(cx+r*math.cos(t))]=(0x30,0x30,0xe0)
a=np.zeros((282,278,3),np.uint8);enemy(a,100,100,math.pi);rm=red_mask(a)
h=heading(rm,(100,100));assert h is not None and min(abs(h-math.pi),2*math.pi-abs(h-math.pi))<math.radians(20),h
assert facing(rm,(100,100),(50,105)) and not facing(rm,(100,100),(150,100))
assert heading(red_mask(np.full((282,278,3),(0x30,0x30,0xe0),np.uint8)),(100,100)) is None
a=ring(120,150);enemy(a,180,150,math.pi)
t=Focus(zone).update([(180,150)],[],a,1);assert t and t.kind==0 and t.level==2 and t.text.startswith('右方'),t and t.text
a=ring(120,150);enemy(a,180,150,0);assert Focus(zone).update([(180,150)],[],a,1) is None
# 對線敵人：在 55～70 px 晃超過 8 秒不算接近，退回去消失也不算；衝進 40 px 內照樣提醒
xs=[190,185,180,178,182,176,180,175,184,178,182,176,180,175,182,177]
a=ring(120,150);f=Focus(zone);now=1.0
for x in xs:
  th=f.update([(x,150)],[],a,now)
  if now-1>=8:assert th is None or th.kind!=0,(now,th.text)
  now+=0.7
f.update([(190,150)],[],a,now);now+=0.7
g=f.update([],[],a,now);assert g is None or g.kind!=1,g.text
f=Focus(zone);now=1.0
for x in xs:f.update([(x,150)],[],a,now);now+=0.7
f.update([(165,150)],[],a,now);now+=0.7
d=f.update([(152,150)],[],a,now);assert d and d.kind==0,d
# 消失的敵人照速度往前推：幾秒後到我身邊就升最高級
f=Focus(zone);f.update([(220,150)],[],a,1.0);f.update([(212,150)],[],a,1.7);now=2.4
while now<=7.4:t=f.update([],[],a,now);now+=.7
assert t and t.level==3 and ('身邊草叢' in t.text or '推估約' in t.text),t and t.text
# 提早預警：115 px 外朝我走就報「約 N 秒到」；兩人同時過來直接最高級
f=Focus(zone);assert f.update([(240,150)],[],a,1.0) is None;assert f.update([(234,150)],[],a,1.7) is None
t=f.update([(228,150)],[],a,2.4);assert t and t.kind==0 and '秒到' in t.text,t and t.text
f=Focus(zone);f.update([(200,150),(120,60)],[],a,1.0);f.update([(192,150),(120,68)],[],a,1.7)
t=f.update([(184,150),(120,76)],[],a,2.4);assert t and t.level==3 and t.text.startswith('2 名敵人'),t and t.text
# 隊友在別處開戰：1 對 1 不報；有人加入變 2 對 2 才報，之後幾秒持續顯示但不重播
f=Focus(zone);me=(120,150)
assert f.update([(200,60)],[me,(190,62)],a,1.0) is None and f.update([(200,60)],[me,(190,62)],a,1.7) is None
t=f.update([(200,60),(205,70)],[me,(190,62),(195,55)],a,2.4)
assert t and t.kind==4 and t.level==2 and t.speak and '友 2、敵 2' in t.text and '可以去支援' in t.text,t and t.text
t=f.update([(200,60),(205,70)],[me,(190,62),(195,55)],a,3.1);assert t and t.kind==4 and not t.speak
# 具體指令：說往哪退；開戰說往哪走
f=Focus(zone);a=ring(120,150);f.update([(190,150)],[],a,1.0);f.update([(180,150)],[],a,1.7)
t=f.update([(165,150)],[],a,2.4);assert '往左' in t.text and t.voice.startswith('右有人來') and f.rx<0,(t.text,t.voice)
t=Focus(zone).update([(160,140),(150,180)],[(120,150),(30,160)],a,1);assert t and '隊友那邊' in t.text,t and t.text
f=Focus(zone);me=(120,150)
f.update([(200,60)],[me,(190,62)],a,1.0);f.update([(200,60)],[me,(190,62)],a,1.7)
t=f.update([(200,60),(205,70)],[me,(190,62),(195,55)],a,2.4);assert t.kind==4 and '往右上走' in t.text,t.text
print('PC focus: all checks passed')
