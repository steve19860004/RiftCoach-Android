import sys,tempfile,wave;sys.path.insert(0,sys.argv[1])
from pathlib import Path
import numpy as np
from announce import Announcer,make_tone,gray
from focus import Threat
class P:
 def __init__(s,log,text,tone):s.alive=True;log.append((text,tone))
 def poll(s):return None if s.alive else 0
 def terminate(s):s.alive=False
clock=[0.0];log=[]
a=Announcer(lambda t,tone:P(log,t,tone),lambda:clock[0])
a.tip('先補魔抗')
assert not a.tick()                      # 剛開始先等 15 秒
clock[0]=5;assert a.threat(Threat(3,0,'','右方有人來，退'));assert log[-1]==('右方有人來，退',True)
clock[0]=6;assert not a.threat(Threat(2,1,'','敵人在左消失'))   # 不打斷等級 3
a.proc.terminate()
clock[0]=7;assert a.threat(Threat(2,1,'','敵人在左消失'));assert log[-1][1] is False
clock[0]=12;assert a.threat(Threat(3,0,'','多名敵人過來，退'))  # 等級 3 打斷等級 2
assert log[-1][1] is True and not log[-2:-1][0][1]
a.proc.terminate()
clock[0]=20;assert not a.tick()          # 威脅剛過不到 15 秒
assert a.tick(dead=True) and log[-1]==('先補魔抗',False)   # 陣亡馬上唸
a.proc.terminate();a.tip('x');a.tip('x');assert a.tips==['x']
clock[0]=30;a.seen(2);clock[0]=44;assert not a.tick();clock[0]=45.1;assert a.tick()
d=Path(tempfile.mkdtemp())/'t.wav';make_tone(d)
with wave.open(str(d)) as w:assert w.getframerate()==22050 and 0.25<w.getnframes()/22050<0.35
im=np.zeros((640,1408,3),np.uint8);im[:]=(40,160,60);assert not gray(im)
im[:]=(90,90,90);im[:,:200]=(0,0,255);assert gray(im)
print('ok')
