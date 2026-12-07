import subprocess as sp,threading,time,shutil
import numpy as np,imageio_ffmpeg
from adb_capture import adb_command
class Stream:
 def __init__(self,serial):
  self.serial=serial;self.latest=None;self.note='連接中';self.quit=threading.Event();self.procs=[];self.lock=threading.Lock();self.active=False;self.fps=0
  self.thread=threading.Thread(target=self.run,daemon=True);self.thread.start()
 def kill(self):
  with self.lock:
   for p in reversed(self.procs):
    if p.poll() is None:p.kill()
 def close(self):
  self.quit.set();self.active=False;self.latest=None;self.kill()
 def spawn(self,args,stdin=None):
  with self.lock:
   if self.quit.is_set():raise InterruptedError()
   p=sp.Popen(args,stdin=stdin,stdout=sp.PIPE,stderr=sp.DEVNULL,creationflags=sp.CREATE_NO_WINDOW)
   self.procs.append(p);return p
 def guard(self):
  while not self.quit.is_set():
   try:self.active=b'com.riotgames.league.wildrifttw/' in adb_command('-s',self.serial,'shell','dumpsys window | grep mCurrentFocus',timeout=2)
   except Exception:self.active=False
   if not self.active:
    self.note='等待遊戲回到前景';self.latest=None;self.kill()
   elif time.monotonic()-self.last>4:self.kill()
   self.quit.wait(.55)
 def run(self):
  self.last=time.monotonic();threading.Thread(target=self.guard,daemon=True).start()
  while not self.quit.is_set():
   if not self.active:self.quit.wait(.15);continue
   try:
    self.last=start=time.monotonic();count=0
    a=self.spawn([shutil.which('adb'),'-s',self.serial,'exec-out','screenrecord','--size','1408x640','--output-format=h264','--time-limit','180','--bit-rate','6000000','-'])
    b=self.spawn([imageio_ffmpeg.get_ffmpeg_exe(),'-loglevel','error','-probesize','32','-analyzeduration','0','-flags','low_delay','-threads','2','-f','h264','-i','pipe:0','-vf',r'select=isnan(prev_selected_t)+gte(t-prev_selected_t\,0.024)','-fps_mode','passthrough','-pix_fmt','bgr24','-f','rawvideo','pipe:1'],a.stdout)
    a.stdout.close()
    while self.active and not self.quit.is_set():
     buf=b.stdout.read(1408*640*3)
     if len(buf)!=1408*640*3 or not self.active:break
     now=time.monotonic();self.last=now;count+=1
     if now-start>=1:self.fps=round(count/(now-start));count=0;start=now
     self.latest=(now,np.frombuffer(buf,np.uint8).reshape(640,1408,3));self.note='USB 即時串流'
   except Exception as e:self.note=str(e)
   finally:
    self.kill()
    for p in self.procs:
     p.wait()
     if p.stdout:p.stdout.close()
    self.procs=[];self.latest=None
   if self.active:self.note='串流中斷，重新連線中'
   self.quit.wait(.4)

