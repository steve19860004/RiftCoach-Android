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
f=Focus(zone);f.update([(200,150)],[],a,1.0);f.update([(185,150)],[],a,1.7);t=f.update([],[],a,2.4)
assert t.kind==1 and t.level==2 and '往你這邊' in t.text,t.text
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
print('PC focus: all checks passed')
