from live import Stream
import tkinter as tk
from tkinter import ttk,filedialog,messagebox
import time,threading,queue,os,subprocess,base64,collections,uuid
from PIL import Image,ImageTk
from engine import *
from build_advice import advice as build_advice,main_role,voice as build_voice
from adb_capture import adb_devices,adb_command,phone_frame
from announce import Announcer,make_tone,gray
cv.setNumThreads(2)
HOME=Path(os.getenv('LOCALAPPDATA',str(Path.home())))/'RiftCoachPC'
HOME.mkdir(exist_ok=True)
DB=HOME/'events.json'
TONE=HOME/'alert.wav'
if not TONE.exists():make_tone(TONE)
def write(rows):
 tmp=HOME/'events.tmp';tmp.write_text(json.dumps(rows,ensure_ascii=False),encoding='utf8');tmp.replace(DB)
def say(s,tone=False):
 code=("(New-Object Media.SoundPlayer '"+str(TONE).replace("'","''")+"').PlaySync()\n" if tone else '')+"""Add-Type -AssemblyName System.Speech
$v=New-Object System.Speech.Synthesis.SpeechSynthesizer
$v.SelectVoice('Microsoft Hanhan Desktop')
$v.Speak('"""+s.replace("'","''")+"')"
 return subprocess.Popen(['powershell','-NoProfile','-EncodedCommand',base64.b64encode(code.encode('utf-16le')).decode()],creationflags=subprocess.CREATE_NO_WINDOW)
def capture(path,stop,q,settings):
 stream=None;laststamp=0
 session=uuid.uuid4().hex;cap=None;frames=collections.deque(maxlen=18);last=-99;key='';begin=time.monotonic();eng=Engine(*settings);total=0
 try:
  if path:
   cap=cv.VideoCapture(path);fps=cap.get(cv.CAP_PROP_FPS)
   if not cap.isOpened() or not 0<fps<300:raise ValueError('無法讀取影片，請選擇 MP4 或 AVI。')
   step=max(1,round(fps*2));idx=0
  else:
   dev=adb_devices()
   if len(dev)!=1:raise ValueError('請連接一台已授權 USB 偵錯的手機。')
   serial=dev[0][0]
   stream=Stream(serial);q.put(('stream',stream))
  while not stop.is_set():
   if path:
    if idx:
     for _ in range(step-1):
      if stop.is_set() or not cap.grab():break
    ok,im=cap.read()
    if not ok:break
    t=idx/fps;idx+=step
   else:
    packet=stream.latest
    if not packet or time.monotonic()-packet[0]>1.5:
     q.put(('status',stream.note));frames.clear();eng=Engine(*settings);stop.wait(.35);continue
    stamp,im=packet
    if stamp==laststamp:stop.wait(.05);continue
    laststamp=stamp;t=stamp-begin
   row,msg=eng.step(im,t)
   th=eng.focus.threat if eng.use_focus else None
   if not path or idx%(step*5)==0 or th:q.put(('status',tm(t)+'　'+('⚠ ' if th and th.level>=2 else '')+msg))
   if th and th.speak and not path:q.put(('alert',th))
   if not path:q.put(('tick',(th.level if th else 0,gray(im))))
   if row:
    thumb=cv.resize(im,(990,450),interpolation=cv.INTER_AREA)
    frames.append((t,cv.imencode('.jpg',thumb,[cv.IMWRITE_JPEG_QUALITY,84])[1].tobytes()))
    new=(row['reason'],row['area'],row['phase'])
    if t-last>=30 or (new!=key and t-last>=9):
     last=t;key=new;total+=1
     uid=time.strftime('%m%d-%H%M%S')+'-'+uuid.uuid4().hex[:7]
     row.update(session=session,id=uid,outcome='',source='影片' if path else '手機',frames=[])
     for ago in (30,12,6,0):
      v,blob=min(frames,key=lambda z:abs(z[0]-t+ago))
      if abs(v-t+ago)>3 or any(r[0]==v for r in row['frames']):continue
      fn=uid+'-'+str(ago)+'.jpg';(HOME/fn).write_bytes(blob);row['frames'].append([v,fn])
     q.put(('row',row))
   if not path:stop.wait(.65)
  q.put(('status','已停止' if stop.is_set() else '影片完成，新增 %d 個片段'%total))
 except Exception as ex:q.put(('status','讀取中止｜'+str(ex)[:150]))
 finally:
  if stream:stream.close()
  if cap is not None:cap.release()
  q.put(('end',None))
class App:
 def __init__(self,r):
  self.stream=None;self.prevstamp=0;self.shown=0;self.fpsStart=time.monotonic();self.fps=0;self.previewing=False
  self.r=r;r.title('激鬥峽谷戰術輔助  /  PC 1.5');r.geometry('1120x830');r.minsize(890,700);r.configure(bg='#101d29')
  self.q=queue.Queue();self.stop=threading.Event();self.running=False;self.voice=Announcer(say);self.frame=0
  self.rows=json.loads(DB.read_text(encoding='utf8')) if DB.exists() else []
  self.status=tk.StringVar(value='待命　｜　選擇影片或連接手機。只在按下開始後取樣。')
  def panel(root):
   a=tk.Frame(root,bg='#101d29');a.pack(fill='x',padx=15,pady=5);return a
  def label(p,s,size=11,c='#d7e5ec'):
   v=tk.Label(p,text=s,bg='#101d29',fg=c,font=('Microsoft JhengHei',size));v.pack(side='left',padx=4);return v
  def btn(p,s,fn,primary=False):
   b=tk.Button(p,text=s,command=fn,bg='#56dbc2' if primary else '#263e52',fg='#0e2330' if primary else 'white',relief='flat',padx=10,pady=5,font=('Microsoft JhengHei',10,'bold'));b.pack(side='left',padx=3);return b
  top=panel(r);label(top,'激鬥峽谷戰術輔助',19,'#66e3ca');label(top,'PC   /   對戰復盤',11)
  btn(top,'USB 開始取樣',lambda:self.start(''),True);btn(top,'匯入錄影',self.choose);btn(top,'停止',self.stop.set);btn(top,'紀錄資料夾',lambda:os.startfile(HOME));btn(top,'清除紀錄',self.clear)
  bar=panel(r);self.inputs=[]
  for name,choices,width in [('我方英雄',sorted(roles),12),('主要對手',sorted(roles),12),('龍坑',['未指定','上半河道','下半河道'],10)]:
   label(bar,name);w=ttk.Combobox(bar,values=choices,width=width);w.pack(side='left');self.inputs.append(w)
  self.inputs[2].configure(state='readonly');self.inputs[2].current(0);label(bar,'龍出生分秒');self.due=ttk.Entry(bar,width=7);self.due.pack(side='left');label(bar,'留空估 6:00',9)
  foes=panel(r);label(foes,'敵方 5 人');self.foes=[]
  for i in range(5):
   w=ttk.Combobox(foes,values=sorted(roles),width=9);w.pack(side='left',padx=2);self.foes.append(w)
   w.bind('<KeyRelease>',lambda e,w=w:self.filter(w));w.bind('<<ComboboxSelected>>',lambda e:self.advise());w.bind('<FocusOut>',lambda e:self.advise())
  btn(foes,'出裝建議（唸出來）',lambda:self.advise(True));btn(foes,'清空敵方',self.clearfoes)
  self.buildtip=tk.Label(r,text='在讀取畫面看到敵方 5 隻英雄後選好（可打字搜尋），就會依陣容給出裝建議。',anchor='w',justify='left',bg='#101d29',fg='#ffd479',font=('Microsoft JhengHei',11),padx=19)
  self.buildtip.pack(fill='x')
  self.inputs[0].bind('<<ComboboxSelected>>',lambda e:self.advise())
  tk.Label(r,textvariable=self.status,anchor='w',bg='#193346',fg='#adeade',padx=16,pady=6).pack(fill='x')
  opts=panel(r);self.follow=tk.BooleanVar(value=True);self.audio=tk.BooleanVar(value=True);self.focus=tk.BooleanVar(value=True)
  for title,opt in [('即時畫面／跟隨最新',self.follow),('只看我的英雄',self.focus),('USB 語音提醒',self.audio)]:
   tk.Checkbutton(opts,text=title,variable=opt,fg='#e3eff5',bg='#101d29',selectcolor='#193346',activebackground='#193346',activeforeground='white').pack(side='left')
  label(opts,'英雄、對手和龍坑請在開始前指定。點左側回看，勾選即時畫面返回。',10)
  self.liveinfo=label(opts,'',10,'#66e3ca');r.after(20,self.preview)
  main=tk.Frame(r,bg='#101d29');main.pack(fill='both',expand=True,padx=16,pady=8)
  left=tk.Frame(main,bg='#101d29');left.pack(side='left',fill='y');right=tk.Frame(main,bg='#101d29');right.pack(side='left',expand=True,fill='both',padx=(12,0))
  self.box=tk.Listbox(left,width=30,bg='#172c3e',fg='#e5f1fe',selectbackground='#25685e',font=('Microsoft JhengHei',11),borderwidth=0,highlightthickness=0,exportselection=False)
  self.box.pack(fill='both',expand=True);self.box.bind('<<ListboxSelect>>',self.select)
  viewport=tk.Frame(right,bg='#08131d');viewport.pack(fill='both',expand=True);viewport.pack_propagate(False)
  self.pic=tk.Label(viewport,bg='#08131d',fg='#a5c1ce',text='選取一段戰例，對照前後站位',font=('Microsoft JhengHei',14));self.pic.pack(fill='both',expand=True)
  tools=panel(right);btn(tools,'較早',lambda:self.move(-1));btn(tools,'較晚',lambda:self.move(1));self.stamp=label(tools,'尚無畫面',10);btn(tools,'朗讀分析',self.speak);btn(tools,'標為有利',lambda:self.tag('有利'));btn(tools,'標為失利',lambda:self.tag('失利'));btn(tools,'取消標記',lambda:self.tag(''))
  self.text=tk.Text(right,height=9,wrap='char',bg='#172c3e',fg='#edf7ff',font=('Microsoft JhengHei',11),padx=10,pady=6,relief='flat');self.text.pack(fill='x')
  label(panel(r),'本機保存最近 100 段遊戲畫面。可見標記可能重疊，無法看見迷霧。個人比對需同英雄、同階段的相似標記。',10,'#9cb9ca')
  for a in self.rows:self.box.insert('end',self.title(a))
  if self.rows:self.box.selection_set(0);self.show()
  self.pic.bind('<Configure>',lambda e:self.paint());r.after(150,self.poll);r.protocol('WM_DELETE_WINDOW',self.close)
 def filter(self,w):
  typed=w.get().strip()
  w.configure(values=[n for n in sorted(roles) if typed in n] if typed else sorted(roles))
  if typed in roles:self.advise()
 def clearfoes(self):
  for w in self.foes:w.set('');w.configure(values=sorted(roles))
  self.advise()
 def advise(self,speak=False):
  hero=self.inputs[0].get().strip()
  names=[w.get().strip() for w in self.foes]
  names=[n for n in names if n in roles]
  lines=build_advice(main_role(hero,roles),names,roles)
  if not lines:
   self.buildtip.config(text='出裝建議：至少選 3 隻敵方英雄（目前 %d 隻）。'%len(names));return
  self.buildtip.config(text='\n'.join(lines))
  if speak:self.voice.manual(build_voice(lines))
  return lines
 def select(self,event):
  self.follow.set(False);self.show()
 def preview(self):
  self.r.after(16,self.preview)
  if not self.stream or not self.follow.get():
   if self.previewing:
    self.previewing=False;self.liveinfo.config(text='回看');self.pic.config(image='',text='等待畫面');self.paint()
   return
  self.previewing=True
  packet=self.stream.latest
  now=time.monotonic()
  if not packet or now-packet[0]>1.5:
   self.pic.config(image='',text=self.stream.note);self.liveinfo.config(text='等待訊號');return
  stamp,im=packet
  if stamp==self.prevstamp:return
  self.prevstamp=stamp
  scale=min(self.pic.winfo_width()/1408,self.pic.winfo_height()/640,1)
  if scale<.05:return
  rgb=cv.cvtColor(cv.resize(im,(int(1408*scale),int(640*scale))),cv.COLOR_BGR2RGB)
  self.photo=ImageTk.PhotoImage(Image.fromarray(rgb));self.pic.config(image=self.photo,text='')
  self.shown+=1;self.stamp.config(text='USB 即時')
  if now-self.fpsStart>=1:
   self.fps=round(self.shown/(now-self.fpsStart));self.fpsStart=now;self.shown=0
   self.liveinfo.config(text='即時  %d FPS'%self.fps)
 def title(self,a):return tm(a['game'] if a['game'] is not None else a['t'])+'  '+a['area']+'  '+a['reason']+' '+a['outcome']
 def choose(self):
  if self.running:return
  p=filedialog.askopenfilename(filetypes=[('錄影','*.mp4 *.mkv *.avi *.mov')])
  if p:self.start(p)
 def start(self,p):
  if self.running:return
  hero,foe,side=self.inputs;d=self.due.get().strip()
  try:
   m,s=map(int,(d or '0:00').split(':'));assert 0<=m<=90 and 0<=s<60
  except Exception:self.status.set('請用分:秒，例如 10:45');return
  self.follow.set(True);self.running=True;self.stop.clear();self.status.set('正在分析…')
  if not p:
   self.voice=Announcer(say);lines=self.advise()
   if lines:self.voice.tip(build_voice(lines))
  self.worker=threading.Thread(target=capture,args=(p,self.stop,self.q,(hero.get(),foe.get(),max(0,side.current()),60*m+s,self.focus.get())),daemon=True);self.worker.start()
 def poll(self):
  while not self.q.empty():
   typ,a=self.q.get()
   if typ=='status':self.status.set(a)
   elif typ=='stream':self.stream=a
   elif typ=='end':self.stream=None;self.running=False
   elif typ=='alert':
    if self.audio.get():self.voice.threat(a)
   elif typ=='tick':
    self.voice.seen(a[0])
    if self.audio.get():self.voice.tick(a[1])
   else:
    self.rows.insert(0,a);self.box.insert(0,self.title(a))
    if len(self.rows)>100:
     old=self.rows.pop();self.box.delete('end')
     for _,n in old['frames']:(HOME/Path(n).name).unlink(missing_ok=True)
    write(self.rows)
    if len(self.rows)==1 or self.follow.get():
     self.box.selection_clear(0,'end');self.box.selection_set(0);self.box.see(0);self.show()
  self.r.after(200,self.poll)
 def current(self):
  ix=self.box.curselection();return self.rows[ix[0]] if ix else None
 def show(self):
  a=self.current()
  if not a:return
  self.frame=len(a['frames'])-1;self.paint()
  self.text.delete('1.0','end');self.text.insert('end','　'.join([a['source'],a['hero'],a['phase'],a['reason']])+'\n'+a['snap']+'。'+a['trend']+'\n'+a['advice']+'\n'+a['heroTip']+'\n'+similar(a,self.rows))
 def paint(self):
  if self.stream and self.follow.get():return
  a=self.current()
  if not a or not a['frames']:return
  self.frame=min(self.frame,len(a['frames'])-1);t,n=a['frames'][self.frame];self.stamp.config(text='取樣 '+tm(t))
  try:
   with Image.open(HOME/Path(n).name) as im:
    im.thumbnail((max(100,self.pic.winfo_width()),max(50,self.pic.winfo_height())))
    self.photo=ImageTk.PhotoImage(im);self.pic.config(image=self.photo,text='')
  except OSError:self.pic.config(image='',text='畫面檔案缺失')
 def move(self,d):
  self.follow.set(False)
  if self.current():self.frame=max(0,min(len(self.current()['frames'])-1,self.frame+d));self.paint()
 def tag(self,s):
  a=self.current()
  if not a:return
  a['outcome']=s;i=self.box.curselection()[0];self.box.delete(i);self.box.insert(i,self.title(a));self.box.selection_set(i);write(self.rows);self.show()
 def speak(self):
  a=self.current()
  if a:
   self.voice.manual(a['snap']+'。'+a['trend']+a['advice']+a['heroTip'])
 def clear(self):
  if self.running:self.status.set('請先停止取樣');return
  if not messagebox.askyesno('清除紀錄','刪除本機教練的全部戰例、畫面及標記？'):return
  for a in self.rows:
   for _,n in a['frames']:
    if Path(n).suffix=='.jpg':(HOME/Path(n).name).unlink(missing_ok=True)
  self.rows=[];write([]);self.box.delete(0,'end');self.pic.config(image='',text='已清除');self.text.delete('1.0','end')
 def close(self):
  self.stop.set()
  self.voice.stop()
  if self.running:self.status.set('正在儲存…');self.r.after(300,self.close)
  else:self.r.destroy()
if __name__=='__main__':
 import sys
 root=tk.Tk();app=App(root)
 if '--live' in sys.argv:root.after(300,lambda:app.start(''))
 root.mainloop()




