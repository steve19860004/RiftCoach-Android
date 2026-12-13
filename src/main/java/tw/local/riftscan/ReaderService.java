package tw.local.riftscan;

import android.accessibilityservice.*;
import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.ArrayDeque;
import android.content.SharedPreferences;
import java.util.concurrent.*;

public class ReaderService extends AccessibilityService {
    final Handler h=new Handler(Looper.getMainLooper());
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final Runnable tick=this::poll;
    Names names; Jungle jungle;
    MatchHud match;
    final Voice voice=new Voice(); final MapAlerts mapAlerts=new MapAlerts();
    final Focus focus=new Focus(); final Speaker speaker=new Speaker(); final Timing timing=new Timing(); final SpellTimer spells=new SpellTimer();
    Radar radar; TextView flashButton; int radarLevel; boolean radarWanted;
    String threatTip=""; long threatTipAt=-100000;
    String compositionTip="";
    final int[] mapPixels=new int[MapAlerts.W*MapAlerts.H];
    // Reuse a single 278x282 map tile instead of allocating and recycling two bitmaps per frame.
    final Bitmap mapTile=Bitmap.createBitmap(MapAlerts.W,MapAlerts.H,Bitmap.Config.ARGB_8888);
    final Canvas mapCanvas=new Canvas(mapTile);
    final Paint mapPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    final Rect mapSrc=new Rect();
    final Rect mapDst=new Rect(0,0,MapAlerts.W,MapAlerts.H);
    String mapHint(Bitmap im,long now){
        int w=im.getWidth(),h=im.getHeight();
        int left=Math.round(w*44f/900),top=Math.round(h*3f/409);
        mapSrc.set(left,top,Math.round(w*183f/900),Math.round(h*144f/409));
        mapCanvas.drawBitmap(im,mapSrc,mapDst,mapPaint);
        mapTile.getPixels(mapPixels,0,MapAlerts.W,0,0,MapAlerts.W,MapAlerts.H);
        int game=match.current(now);
        int side=getSharedPreferences("scan",0).getInt("dragonSide",0);
        mapAlerts.pitSide=jungle.side=side; mapAlerts.pitLeft=match.until(0,game); mapAlerts.estimated=match.pitDue[0]<=game; if(side==0)return mapAlerts.update(mapPixels,now,match.imminent(game));
        return mapAlerts.update(mapPixels,now,match.nearRiver(game,side==1),match.nearRiver(game,side==2));
    }
    boolean busy=false,seen=false,stopped=false;
    final CaptureHealth captureHealth=new CaptureHealth();
    final FrameState frameState=new FrameState();
    long lastHealthWrite;
    long lastBoard=0;
    TextView bubble;
    LinearLayout timerPanel;
    boolean noCapture=false;
    int manual=-1;
    long manualAt;
    static int textTime(CharSequence text){
        if(text==null)return -1;
        String value=text.toString().strip();
        if(!value.matches("[0-9]{1,2}:[0-5][0-9]"))return -1;
        String[] p=value.split(":");return Integer.parseInt(p[0])*60+Integer.parseInt(p[1]);
    }
    int accessibleClock(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null||!"com.riotgames.league.wildrifttw".contentEquals(String.valueOf(root.getPackageName())))return -1;
        Rect screen=new Rect();root.getBoundsInScreen(screen);if(screen.width()<screen.height())return -1;
        ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();queue.add(root);
        for(int visited=0;!queue.isEmpty()&&visited<200;visited++){
            AccessibilityNodeInfo node=queue.remove();Rect b=new Rect();node.getBoundsInScreen(b);
            if(b.centerX()>screen.left+.65*screen.width()&&b.centerY()<screen.top+.10*screen.height()){
                int v=textTime(node.getText());if(v<0)v=textTime(node.getContentDescription());
                if(v>=0)return v;
            }
            for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo child=node.getChild(i);if(child!=null)queue.add(child);}
        }
        return -1;
    }
    int manualNow(long now){return manual<0?-1:manual+(int)((now-manualAt)/1000);}
    void closePanel(){if(timerPanel!=null){((WindowManager)getSystemService(WINDOW_SERVICE)).removeViewImmediate(timerPanel);timerPanel=null;}}
    void editTimer(){
        if(timerPanel!=null){closePanel();return;}
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(16,8,16,8);
        panel.setBackgroundColor(0xf0252933);timerPanel=panel;
        TextView title=new TextView(this);title.setText("對照右上角遊戲時間（分／秒）");title.setTextColor(-1);panel.addView(title);
        LinearLayout pickers=new LinearLayout(this);panel.addView(pickers);
        int value=Math.max(0,manualNow(SystemClock.elapsedRealtime()));
        NumberPicker m=new NumberPicker(this),s=new NumberPicker(this);
        for(NumberPicker picker:new NumberPicker[]{m,s}){picker.setMinValue(0);picker.setMaxValue(picker==m?99:59);picker.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);pickers.addView(picker);}
        m.setValue(Math.min(99,value/60));s.setValue(value%60);
        LinearLayout actions=new LinearLayout(this);panel.addView(actions);
        Button sync=new Button(this);sync.setText("同步");actions.addView(sync);
        sync.setOnClickListener(v->{manual=m.getValue()*60+s.getValue();manualAt=SystemClock.elapsedRealtime();closePanel();});
        Button clear=new Button(this);clear.setText("新局歸零");actions.addView(clear);
        clear.setOnClickListener(v->{manual=0;manualAt=SystemClock.elapsedRealtime();java.util.Arrays.fill(match.pitDue,-1);match.roleTip="";closePanel();});
        Button cancel=new Button(this);cancel.setText("取消");actions.addView(cancel);cancel.setOnClickListener(v->closePanel());
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.CENTER;
        ((WindowManager)getSystemService(WINDOW_SERVICE)).addView(panel,lp);
    }

    boolean inGame(){
        AccessibilityNodeInfo node=getRootInActiveWindow();if(node==null)return false;
        return "com.riotgames.league.wildrifttw".contentEquals(String.valueOf(node.getPackageName()));
    }
    protected void onServiceConnected(){try{getSharedPreferences("scan",0).edit().putBoolean("serviceReady",true).apply();review=new Review(getSharedPreferences("scan",0));jungle=new Jungle(this);mapAlerts.jungle=jungle;names=new Names(this);match=new MatchHud(this);speaker.start(this);loadFlash();h.post(tick);}catch(Exception e){report("服務啟動失敗",e);Toast.makeText(this,getString(R.string.app_name)+"無法啟動，請到助手「檢查服務與辨識速度」查看原因",Toast.LENGTH_LONG).show();disableSelf();}}
    public void onAccessibilityEvent(AccessibilityEvent event){}
    public void onInterrupt(){hide();}
    /** Records an unexpected failure so 「檢查服務與辨識速度」 can show it instead of failing silently. */
    void report(String where,Throwable e){
        android.util.Log.w("RiftCoach",where,e);
        SharedPreferences s=getSharedPreferences("scan",0);
        s.edit().putInt("crashes",s.getInt("crashes",0)+1)
            .putString("lastError",new java.text.SimpleDateFormat("MM/dd HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date())+" "+where+"："+e.getClass().getSimpleName()+(e.getMessage()==null?"":" "+e.getMessage())).apply();
    }
    void hide(){voice.stop();closePanel();hideFlash();if(bubble!=null){((WindowManager)getSystemService(WINDOW_SERVICE)).removeViewImmediate(bubble);bubble=null;}}
        long dangerUntil,activeUntil,pulse;
    String compact=""; Coach coach=new Coach(); Review review; long cleared; int[] hudPixels=new int[900*409];
    void detachBubble(){if(bubble!=null){getSystemService(WindowManager.class).removeViewImmediate(bubble);bubble=null;}}
    void style(TextView v,SharedPreferences s){
        Opacity.apply(v,s);v.setTextSize(s.getInt("font",13));v.setMaxWidth((int)(s.getInt("width",380)*getResources().getDisplayMetrics().density));
        boolean danger=SystemClock.elapsedRealtime()<dangerUntil;
        // 2026-12-08 實機截圖：疊在遊戲畫面上太淡看不清楚，淡化改 0.68 並加黑色描邊陰影
        v.setShadowLayer(4f,0f,1f,0xff000000);
        v.setAlpha(!noCapture&&s.getBoolean("fade",true)&&!danger?.68f:1f);
        if(danger&&s.getBoolean("fade",true))v.setTextColor(0xffffffff);
    }
    void display(String message){
        SharedPreferences cfg=getSharedPreferences("scan",0);
        int mode=noCapture?0:cfg.getInt("style",0);
        if(mode==2){detachBubble();return;}
        if(mode==1)message=compact.isEmpty()?message.split("\n")[0]:compact;
        if(bubble!=null){if(!message.contentEquals(bubble.getText()))bubble.setText(message);style(bubble,cfg);applyRadar(cfg,mode);return;}
        bubble=new TextView(this);bubble.setText(message);bubble.setTextColor(-1);
        bubble.setMaxWidth((int)(380*getResources().getDisplayMetrics().density));bubble.setTextSize(13);style(bubble,cfg);bubble.setPadding(14,8,14,8);
        WindowManager wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
        if(!noCapture&&cfg.getBoolean("locked",false))lp.flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;lp.setTitle(getString(R.string.app_name));lp.gravity=Gravity.TOP|Gravity.LEFT;
        TextView view=bubble;
        if(noCapture)view.setOnClickListener(v->editTimer());
        SharedPreferences prefs=getSharedPreferences("scan",0);
        class Drag implements View.OnTouchListener {
            float fx=prefs.getFloat("bubbleX",.5f),fy=prefs.getFloat("bubbleY",0f),downX,downY;
            int startX,startY,maxX,maxY;
            boolean moving;
            void limits(){
                WindowMetrics metrics=wm.getCurrentWindowMetrics();
                Rect frame=metrics.getBounds();
                android.graphics.Insets insets=metrics.getWindowInsets().getInsets(
                    WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                maxX=Math.max(0,frame.width()-insets.left-insets.right-view.getWidth());
                maxY=Math.max(0,frame.height()-insets.top-insets.bottom-view.getHeight());
            }
            void position(int x,int y){
                x=Math.max(0,Math.min(x,maxX));y=Math.max(0,Math.min(y,maxY));
                if(view.isAttachedToWindow() && (lp.x!=x || lp.y!=y)){
                    lp.x=x;lp.y=y;wm.updateViewLayout(view,lp);
                }
            }
            void restore(){
                if(bubble!=view || moving)return;
                limits();position(Math.round(fx*maxX),Math.round(fy*maxY));
            }
            public boolean onTouch(View v,MotionEvent event){
                switch(event.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        limits();downX=event.getRawX();downY=event.getRawY();
                        startX=lp.x;startY=lp.y;moving=false;return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=event.getRawX()-downX,dy=event.getRawY()-downY;
                        if(Math.hypot(dx,dy)>ViewConfiguration.get(v.getContext()).getScaledTouchSlop())moving=true;
                        if(moving)position(startX+Math.round(dx),startY+Math.round(dy));
                        return true;
                    case MotionEvent.ACTION_UP:
                        if(moving){
                            if(maxX>0)fx=(float)lp.x/maxX;
                            if(maxY>0)fy=(float)lp.y/maxY;
                            prefs.edit().putFloat("bubbleX",fx).putFloat("bubbleY",fy).apply();
                        }else if(noCapture)v.performClick(); else {SharedPreferences prefs=getSharedPreferences("scan",0);int next=(prefs.getInt("dragonSide",0)+1)%3;prefs.edit().putInt("dragonSide",next).apply();Toast.makeText(ReaderService.this,new String[]{"龍坑未指定","龍坑在上半河道","龍坑在下半河道"}[next],Toast.LENGTH_SHORT).show();}
                        moving=false;restore();return true;
                    case MotionEvent.ACTION_CANCEL:
                        moving=false;restore();return true;
                    default:return true;
                }
            }
        }
        Drag drag=new Drag();
        view.setOnTouchListener(drag);
        view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,oright,ob)->{
            if(r-l!=oright-ol || b-t!=ob-ot)view.post(drag::restore);
        });
        try{wm.addView(view,lp);view.post(drag::restore);}catch(RuntimeException e){bubble=null;report("建立浮窗",e);}
        applyRadar(cfg,mode);
    }
    /** 浮窗左邊的小雷達（聚焦模式＋戰術顯示時）。 */
    void applyRadar(SharedPreferences cfg,int mode){
        if(bubble==null)return;
        boolean on=!noCapture&&mode==0&&radarWanted&&focus.me!=null&&cfg.getBoolean("focus",true)&&cfg.getBoolean("radar",true);
        radarWanted=false;
        if(!on){if(bubble.getCompoundDrawablesRelative()[0]!=null)bubble.setCompoundDrawablesRelative(null,null,null,null);return;}
        if(radar==null)radar=new Radar(Math.round(cfg.getInt("radarSize",84)*getResources().getDisplayMetrics().density));
        radar.set(focus,radarLevel);
        if(bubble.getCompoundDrawablesRelative()[0]!=radar){bubble.setCompoundDrawablesRelative(radar,null,null,null);bubble.setCompoundDrawablePadding(Math.round(6*getResources().getDisplayMetrics().density));}
    }
    /** 「閃」按鈕：交閃現後點一下開始計時，冷卻好了會說「閃現好了」；3 秒內再點一下取消。可拖曳。 */
    void updateFlash(SharedPreferences cfg,long now){
        if(!cfg.getBoolean("flashButton",true)||cfg.getInt("style",0)==2&&!cfg.getBoolean("voice",true)){hideFlash();return;}
        float d=getResources().getDisplayMetrics().density;
        if(flashButton==null){
            TextView b=new TextView(this);b.setGravity(Gravity.CENTER);b.setTextColor(-1);b.setTextSize(13);
            android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);bg.setColor(0xaa1d4ed8);bg.setStroke(Math.round(2*d),0xddffffff);b.setBackground(bg);
            int px=Math.round(40*d);
            WindowManager wm=(WindowManager)getSystemService(WINDOW_SERVICE);
            WindowManager.LayoutParams lp=new WindowManager.LayoutParams(px,px,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
            lp.gravity=Gravity.TOP|Gravity.LEFT;lp.setTitle("閃現計時");
            android.util.DisplayMetrics m=getResources().getDisplayMetrics();
            lp.x=Math.round(cfg.getFloat("flashX",.86f)*Math.max(1,m.widthPixels-px));lp.y=Math.round(cfg.getFloat("flashY",.30f)*Math.max(1,m.heightPixels-px));
            b.setOnTouchListener(new View.OnTouchListener(){
                float downX,downY;int sx,sy;boolean moving;
                public boolean onTouch(View v,MotionEvent e){
                    switch(e.getActionMasked()){
                        case MotionEvent.ACTION_DOWN:downX=e.getRawX();downY=e.getRawY();sx=lp.x;sy=lp.y;moving=false;return true;
                        case MotionEvent.ACTION_MOVE:
                            float dx=e.getRawX()-downX,dy=e.getRawY()-downY;
                            if(Math.hypot(dx,dy)>ViewConfiguration.get(v.getContext()).getScaledTouchSlop())moving=true;
                            if(moving){lp.x=Math.max(0,sx+Math.round(dx));lp.y=Math.max(0,sy+Math.round(dy));if(v.isAttachedToWindow())wm.updateViewLayout(v,lp);}
                            return true;
                        case MotionEvent.ACTION_UP:
                            if(moving){android.util.DisplayMetrics mm=getResources().getDisplayMetrics();
                                cfg.edit().putFloat("flashX",(float)lp.x/Math.max(1,mm.widthPixels-px)).putFloat("flashY",(float)lp.y/Math.max(1,mm.heightPixels-px)).apply();}
                            else{long n=SystemClock.elapsedRealtime();boolean started=timing.toggleFlash(n);
                                Toast.makeText(ReaderService.this,started?"閃現計時 "+timing.flashCd+" 秒（3 秒內再點一下取消）":"已取消閃現計時",Toast.LENGTH_SHORT).show();updateFlash(cfg,n);}
                            moving=false;return true;
                        default:return true;
                    }
                }
            });
            try{wm.addView(b,lp);flashButton=b;}catch(RuntimeException ex){report("閃現按鈕",ex);return;}
        }
        int left=timing.flashLeft(now);
        String text=left>0?String.valueOf(left):"閃";
        if(!text.contentEquals(flashButton.getText()))flashButton.setText(text);
        flashButton.setAlpha(left>0?1f:.55f);
    }
    /** 閃現圖示樣本（res/raw/flash.bin，15 × 15 × 3）；沒有樣本時不計敵方閃現。 */
    void loadFlash(){
        int id=getResources().getIdentifier("flash","raw",getPackageName());if(id==0)return;
        try(java.io.DataInputStream s=new java.io.DataInputStream(getResources().openRawResource(id))){
            int[] r=new int[675];for(int i=0;i<675;i++)r[i]=s.readUnsignedByte();spells.flashRef=r;
        }catch(java.io.IOException e){report("閃現樣本載入",e);}
    }
    long hudAt;
    /** 對局結束（遊戲畫面消失 15 秒以上）時，用一句話報本局被抓幾次、提醒提前幾秒。每局只報一次。 */
    void endSummary(SharedPreferences cfg){
        if(review==null||review.told||review.game<180||!cfg.getBoolean("endSummary",true))return;
        String brief=review.brief();if(brief.isEmpty())return;
        review.told=true;review.save();
        Toast.makeText(this,brief,Toast.LENGTH_LONG).show();
    }
    void hideFlash(){if(flashButton!=null){try{((WindowManager)getSystemService(WINDOW_SERVICE)).removeViewImmediate(flashButton);}catch(RuntimeException ignored){}flashButton=null;}}
    void applyOpponent(){
        SharedPreferences prefs=getSharedPreferences("scan",0);
        String report=prefs.getString("boardReport","");if(report.isEmpty()||lastBoard==0)return;
        String[] lines=report.split("\\n");
        if(lines.length<4)return;
        String foe=prefs.getString("opponent","");
        if(foe.isEmpty()&&prefs.getBoolean("focus",true)){int row=focus.laneFoe();if(row>=0&&focus.enemyNames[row]!=null)foe=focus.enemyNames[row];}
        match.roleTip=lines[lines.length-1];
        if(!foe.isEmpty()&&lines[0].startsWith("我的英雄：")&&lines[2].startsWith("敵方　")&&
            java.util.Arrays.asList(lines[2].substring(3).split("、")).contains(foe)){
            String me=myHero();
            try{if(names.roles.has(me))match.roleTip=names.matchup(me,foe).replace("若對線","對線");}catch(Exception ignored){}
        }
    }
    /** 記分板反白列讀到的英雄；在主畫面手動指定時以手動為準。 */
    String myHero(){
        SharedPreferences p=getSharedPreferences("scan",0);
        String manual=p.getString("myHero","");if(!manual.isEmpty())return manual;
        String r=p.getString("boardReport","");
        return r.startsWith("我的英雄：")?r.split("\\n")[0].substring(5):"待確認";
    }
    /** 聚焦模式：只顯示跟「我的英雄」有關的提醒。 */
    String focusFrame(SharedPreferences config,long now,long requested){
        Field field=jungle.field;int game=match.current(now);
        java.util.List<MapAlerts.Mark> red=mapAlerts.cacheRed==null?java.util.List.of():mapAlerts.cacheRed;
        java.util.List<MapAlerts.Mark> blue=mapAlerts.cacheBlue==null?java.util.List.of():mapAlerts.cacheBlue;
        Focus.Threat t=focus.update(red,blue,mapPixels,now,field,field.low>=2,jungle::who,game);
        review.focus=true;
        if(t!=null){activeUntil=now+7500;if(t.level>=2&&t.kind!=Focus.FIGHT)dangerUntil=now+3000;}
        if(focus.deathAt>=0)review.death(Math.max(0,game-(int)((now-focus.deathAt)/1000)),MapAlerts.ZONES[focus.deathZone],focus.deathNote);
        radarLevel=t!=null&&t.kind<Focus.FIGHT?t.level:0;radarWanted=true;
        if(t!=null&&t.speak){
            boolean sounded=config.getBoolean("voice",true)&&speaker.say(this,voice,t.voice);
            if(sounded)voice.last=now;
            config.edit().putString("lastAlert",(t.kind==Focus.FIGHT?"最近開戰提醒：":"最近突襲提醒：")+t.text+" "+(sounded?"已播放":"未播放")+"｜"+MatchHud.time(Math.max(0,game))).apply();
        }
        review.threat(game,t);
        // 關鍵時機：龍／巴龍提早移動、閃現冷卻
        Focus.Threat obj=config.getBoolean("timing",true)?timing.objective(focus.me,game,match.until(0,game),match.pitDue[1]>game?match.pitDue[1]-game:-1,config.getInt("dragonSide",0)):null;
        boolean busyVoice=t!=null&&t.speak;
        if(obj!=null&&obj.speak&&!busyVoice&&config.getBoolean("voice",true)){busyVoice=speaker.say(this,voice,obj.voice);if(busyVoice)voice.last=now;}
        timing.flashCd=config.getInt("flashCd",150);
        // 閃現好了：這一幀語音被別的提醒佔用時先不消耗，下一幀再播，不會漏報
        if(!busyVoice&&config.getBoolean("voice",true)&&timing.flashReady(now)&&speaker.say(this,voice,"閃現好了")){voice.last=now;busyVoice=true;}
        updateFlash(config,now);
        spells.haste=config.getInt("summonerHaste",0);
        int ready=busyVoice||!config.getBoolean("voice",true)?-1:spells.justReady(now);
        if(ready>=0&&speaker.say(this,voice,"對面"+spells.name(ready).replace(" ","")+"閃現好了")){voice.last=now;busyVoice=true;}
        DragonPlan plan=mapAlerts.plan;
        boolean atPit=focus.me!=null&&mapAlerts.pitSide!=0&&!plan.text.isEmpty()&&DragonPlan.near(focus.me,mapAlerts.pitSide);
        review.frame(game,field,mapAlerts.pitLeft,mapAlerts.pitSide,atPit?plan.cue:-1,now);
        coach.me=focus.me;coach.observe(getApplicationContext(),config,mapAlerts,mapPixels,game,now,review);
        String hero=myHero(),head;
        if(t!=null){
            head=t.text;
            if(t.kind==Focus.COUNT){
                head+="\n"+(t.enemyCountConfirmed?"敵方人數：連續畫面確認":"敵方人數：待確認");
            }else if(t.kind!=Focus.FIGHT){
                head+="\n"+ThreatConfidence.labelFor(t,focus.me,red,mapAlerts.localFoes);
            }
        }
        else if(focus.me==null)head="我："+hero+"｜小地圖位置待確認";
        else head="我："+hero+"｜"+MapAlerts.ZONES[MapAlerts.zone(focus.me)]+" 附近敵 "+focus.enemiesNear+"、友 "+focus.alliesNear;
        StringBuilder out=new StringBuilder(head);
        if(obj!=null&&(t==null||t.kind>=Focus.FIGHT||t.level<3))out.append("\n").append(obj.text);
        int fl=timing.flashLeft(now);if(fl>0)out.append("\n閃現 ").append(fl).append(" 秒");
        String foeFlash=spells.line(now);if(!foeFlash.isEmpty())out.append("\n").append(foeFlash);
        if(atPit)out.append("\n").append(plan.text);
        if(!field.lane.isEmpty()&&focus.me!=null&&field.lane.startsWith(MapAlerts.ZONES[MapAlerts.zone(focus.me)]))out.append("\n").append(field.lane).append("｜你這路，留意回防");
        String brief=match.brief(game);if(!brief.isEmpty())out.append("\n").append(brief);
        if(t==null){String tip=!threatTip.isEmpty()&&now-threatTipAt<25000?threatTip:match.roleTip;if(!tip.isEmpty())out.append("\n").append(tip);
            if(!compositionTip.isEmpty()&&game>=0&&game<=420)out.append("\n").append(compositionTip);
        }
        compact=head+(brief.isEmpty()?"":"｜"+brief);
        if(config.getBoolean("voice",true)&&atPit&&(t==null||!t.speak)){
            int cue=plan.pending(now);
            if(cue>=0){voice.announce(this,cue,now);if(voice.last==now){plan.said=cue;plan.spoken=now;}}
        }
        if(now-pulse<2800)config.edit().putLong("lag",SystemClock.elapsedRealtime()-requested).apply();
        return out.toString();
    }
    void poll(){
        if(stopped)return;
                long tickAt=SystemClock.elapsedRealtime();
        SharedPreferences config=getSharedPreferences("scan",0);
        int wait=Options.delay(config,getSystemService(PowerManager.class),tickAt<activeUntil);
                boolean fast=config.getBoolean("urgent",true)&&config.getBoolean("mapAlerts",true)&&!false;
        int heat=getSystemService(PowerManager.class).getCurrentThermalStatus();
        if(fast&&heat<PowerManager.THERMAL_STATUS_MODERATE&&!getSystemService(PowerManager.class).isPowerSaveMode()&&config.getInt("speed",1)!=0)wait=config.getInt("speed",1)==2?450:600;
        h.postDelayed(tick,wait);
        if(tickAt-pulse>4000){pulse=tickAt;config.edit().putLong("pulse",System.currentTimeMillis()).putString("status","取樣間隔 "+wait+" 毫秒｜"+(busy?"處理中":noCapture?"不擷取":"自動辨識")+"｜熱狀態 "+getSystemService(PowerManager.class).getCurrentThermalStatus()).apply();}
        if(tickAt-lastHealthWrite>4000){lastHealthWrite=tickAt;config.edit().putString("captureHealth",captureHealth.status(tickAt,inGame(),true,bubble!=null,config.getInt("style",0)==2)).putString("minimapTiming",captureHealth.minimapTiming()).putString("frameState",frameState.current().name()).putInt("captureSuccess",captureHealth.successes).putInt("captureFailures",captureHealth.failures).putInt("staleFrames",captureHealth.staleFrames).apply();}
        if(config.getLong("cleared",0)!=cleared){cleared=config.getLong("cleared",0);coach=new Coach();review=new Review(config);}if(!inGame()){frameState.reset();coach.clear();if(seen||bubble!=null){review.save();endSummary(config);}mapAlerts.reset();focus.reset();hide();seen=false;return;}
        boolean chosen=false;
        if(chosen!=noCapture){hide();noCapture=chosen;manual=-1;match.confirmed=-1;match.previous=-1;java.util.Arrays.fill(match.pitDue,-1);match.roleTip="";}
        if(noCapture){
            long now=SystemClock.elapsedRealtime();int value=accessibleClock();
            match.observe(value,now);int direct=match.current(now);
            if(direct>=0){manual=-1;display("遊戲時鐘　"+match.messageAt(direct));}
            else if(manual>=0)display("手動同步　"+match.messageAt(manualNow(now)));
            else display("大型物件倒數｜點此同步對局時間");
            return;
        }
        applyOpponent();
        if(busy)return;
        busy=true;
        final long requested=SystemClock.elapsedRealtime();
        takeScreenshot(Display.DEFAULT_DISPLAY,getMainExecutor(),new TakeScreenshotCallback(){
            public void onFailure(int code){frameState.captureInterrupted();captureHealth.failure(SystemClock.elapsedRealtime(),code);config.edit().putInt("errors",config.getInt("errors",0)+1).apply();busy=false;if(match.current(SystemClock.elapsedRealtime())<0)hide();}
            public void onSuccess(ScreenshotResult result){
                Bitmap[] owned={null};
                try(HardwareBuffer buffer=result.getHardwareBuffer()){
                    if(stopped||!inGame()||false){busy=false;return;}
                    long received=SystemClock.elapsedRealtime();
                    if(received-requested>2000){frameState.captureInterrupted();captureHealth.stale();busy=false;return;}
                    long frameAt=requested+(received-requested)/2;
                    Bitmap hardware=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
                    if(hardware==null){
                        frameState.captureInterrupted();
                        busy=false;
                        return;
                    }
                    Bitmap source;
                    try{
                        source=hardware.copy(Bitmap.Config.ARGB_8888,false);
                    }finally{
                        hardware.recycle();
                    }
                    if(source==null){
                        frameState.captureInterrupted();
                        busy=false;
                        return;
                    }
                    owned[0]=source;
                    Bitmap im=GameFrame.normalize(source,names);owned[0]=im;
                    if(!Names.aspect(im)){
                        frameState.observe(true,false,false,false);
                        mapAlerts.reset();
                        focus.reset();
                        hideFlash();
                        hide();
                        im.recycle();
                        busy=false;
                        return;
                    }
                    Bitmap small=Bitmap.createScaledBitmap(im,900,409,true);
                    boolean board,hud;
                    try{
                        board=names.board(small);
                        hud=names.hud(small);
                        captureHealth.success(received,received-requested);
                        if(!board&&config.getBoolean("mapAlerts",true)){
                            small.getPixels(hudPixels,19*900+192,900,192,19,100,14);
                            small.getPixels(hudPixels,148*900+425,900,425,148,73,25);
                            jungle.field.hud(hudPixels);
                        }
                    }finally{
                        if(small!=im)small.recycle();
                    }
                    long now=SystemClock.elapsedRealtime();
                    int clock=match.readClock(im);
                    if(match.observe(clock,frameAt)){getSharedPreferences("scan",0).edit().remove("dragonSide").remove("opponent").remove("boardReport").remove("myHero").apply();review.save();coach=new Coach();review=new Review(config);jungle.field=new Field();mapAlerts.reset();jungle.newMatch();focus.newMatch();timing.newMatch();spells.newMatch();threatTip="";compositionTip="";seen=false;lastBoard=0;}
                    hud=hud||match.current(now)>=0;
                    frameState.observe(true,board,hud,true);
                    if(hud||board)hudAt=now;else if(now-hudAt>15000)endSummary(config);
                    String hint="";compact="";
                    boolean focusOn=config.getBoolean("focus",true),mapOn=config.getBoolean("mapAlerts",true);
                    if(hud&&!board&&getSharedPreferences("scan",0).getBoolean("mapAlerts",true)){
                        long mapStarted=SystemClock.elapsedRealtime();
                        hint=mapHint(im,now);
                        captureHealth.minimapProcessed(SystemClock.elapsedRealtime()-mapStarted,mapAlerts.reusedDetections);
                        if(focusOn){hint=focusFrame(config,now,requested);}else{
                        Surprise alarm=mapAlerts.surprise;
                        boolean warning=fast&&now<alarm.until&&alarm.zone>=0;
                        if(fast&&mapAlerts.urgent){
                            dangerUntil=now+3000;
                            boolean sounded=config.getBoolean("voice",true)&&voice.play(ReaderService.this,alarm.close?26:27+alarm.zone);
                            if(sounded){voice.last=now;voice.next[alarm.zone]=now+3500;}
                            config.edit().putString("lastAlert","最近快報："+MapAlerts.ZONES[alarm.zone]+" "+(sounded?"已播放":"未播放")+"｜"+MatchHud.time(Math.max(0,match.current(now)))).apply();
                        }
                                                DragonPlan plan=mapAlerts.plan;
                        int game=match.current(now),left=mapAlerts.pitLeft;
                        Field field=jungle.field;
                        String route=field.route(now);
                        boolean fresh=review.boardAt>=0&&game>=review.boardAt&&game-review.boardAt<=60;
                        boolean behind=fresh&&review.gap!=Integer.MIN_VALUE&&review.gap<=-2000;
                        String caution=field.low>=2?"疑似低血量":field.dead>0?"疑似 "+field.dead+" 名隊友復活中":behind?"上次經濟落後 "+(-review.gap):"";
                        if(!caution.isEmpty()&&plan.cue==21){plan.cue=22;plan.text=plan.text.split("\n")[0]+"\n人數優勢仍有風險，核對血量和支援";}
                        if(plan.cue==19||plan.cue==23||jungle.zone>=0||field.low>=2||mapAlerts.voiceZone>=0||!field.lane.isEmpty())dangerUntil=now+4500;
                        if(field.enemies>0||left>0&&left<=60||field.low>=2)activeUntil=now+7500;
                        review.frame(game,field,left,mapAlerts.pitSide,plan.cue,now);coach.observe(getApplicationContext(),config,mapAlerts,mapPixels,game,now,review);
                        if(field.dead>0||behind)dangerUntil=now+3000;String first=!caution.isEmpty()?caution:!route.isEmpty()?route:!field.lane.isEmpty()?field.lane:!field.group.isEmpty()?field.group:"地圖觀察中";
                        compact=first+(left>0?"｜龍 "+MatchHud.time(left):"");
                        if(now-pulse<2800)config.edit().putLong("lag",SystemClock.elapsedRealtime()-requested).apply();
                        if(getSharedPreferences("scan",0).getBoolean("voice",true)){
                            int cue=plan.pending(now);
                            int jg=jungle.zone<0?-1:9+jungle.zone;
                            int clip=cue>=0&&now>=voice.next[cue]&&(cue==19||cue==23)?cue:jg>=0&&now>=voice.next[jg]?jg:cue>=0&&now>=voice.next[cue]?cue:mapAlerts.voiceZone;
                            if(field.low>=2&&now>=voice.next[24])clip=24;else if(clip<0&&!field.lane.isEmpty())clip=25;voice.announce(ReaderService.this,clip,now);
                            if(cue>=0&&clip==cue&&voice.last==now){plan.said=cue;plan.spoken=now;}
                        }
                        if(!plan.text.isEmpty())hint=plan.text;else if(!coach.shortTip.isEmpty())hint=coach.shortTip+"\n"+hint;
                                                String note=(!caution.isEmpty()?caution+"　":"")+(!route.isEmpty()?route:field.lane);
                        if(!note.isEmpty())hint=note+"\n"+hint;if(fresh&&review.gap!=Integer.MIN_VALUE&&plan.text.isEmpty()&&game-review.boardAt<=12)hint="經濟差約 "+(review.gap>0?"+":"")+review.gap+"｜"+hint;
                        if(plan.text.isEmpty()&&hint.isEmpty()&&fresh&&!review.tip.isEmpty())hint=review.tip;if(warning){compact=(alarm.close?"注意附近｜":"新紅點｜")+MapAlerts.ZONES[alarm.zone];hint=compact;display(compact);im.recycle();busy=false;return;}
                        }
                    }else{mapAlerts.reset();focus.reset();if(!hud)hideFlash();}
                    if(board){detachBubble();activeUntil=now+7500;}else if(focusOn&&mapOn&&hud){display(hint);}else if(hud&&!board&&!mapAlerts.plan.text.isEmpty()){display(hint);}else if(hud||board){display((jungle.label.isEmpty()?"":jungle.label+"\n")+match.message(now)+(hint.isEmpty()?"":"\n"+hint));}else{hide();}
                    if(board&&(!seen||now-lastBoard>8000)&&now-lastBoard>3000){detachBubble();
                        seen=true;lastBoard=now;
                        int boardTime=match.boardTime(clock,frameAt);
                        worker.submit(()->{BoardStats[] stats={null};String msg;int[] pits={-1,-1};try{pits=names.readPits(im);msg=names.read(im);jungle.board(im,msg);if(config.getBoolean("enemyFlash",true)&&spells.ready()){try{Bitmap sb=Bitmap.createScaledBitmap(im,1100,500,true);int[] sp;
                                    try{
                                        sp=new int[550000];
                                        sb.getPixels(sp,0,1100,0,0,1100,500);
                                    }finally{
                                        if(sb!=im)sb.recycle();
                                    }
                                    long t0=SystemClock.elapsedRealtime();h.post(()->spells.board(sp,1100,t0));}catch(RuntimeException e){report("敵方閃現",e);}}try{stats[0]=BoardStats.read(names,im,msg);}catch(Exception e){report("記分板統計",e);}}catch(Exception e){report("記分板讀名",e);msg="讀名失敗，請重新開啟記分板。";}finally{im.recycle();}
                            final int[] timers=pits;final String report=msg;h.post(()->{busy=false;if(stopped)return;
                                getSharedPreferences("scan",0).edit().putString("last",report).apply();
                                match.sync(boardTime,timers); if(stats[0]!=null)review.board(boardTime,stats[0]);
                                String[] lines=report.split("\\n");
                                if(lines.length>3){getSharedPreferences("scan",0).edit().putString("boardReport",report).apply();applyOpponent();compositionTip=names.composition(report);}
                                for(String line:lines)if(line.startsWith("敵方　")){
                                    String[] foes=line.substring(3).split("、");
                                    for(int i=0;i<5&&i<foes.length;i++){focus.enemyNames[i]=foes[i];spells.names[i]=foes[i];}
                                    threatTip=names.threats(myHero(),foes);threatTipAt=SystemClock.elapsedRealtime();
                                }
                                if(inGame()&&stats[0]!=null)config.edit().putString("last",report+"\n"+stats[0].summary()).apply();
                            });});
                        owned[0]=null;
                        return;
                    }
                    if(!board)seen=false;
                    im.recycle();busy=false;
                }catch(RuntimeException ex){
                    // 例外時也要釋放整張截圖，否則每次出錯都會留下一張全螢幕點陣圖
                    if(owned[0]!=null)owned[0].recycle();
                    frameState.captureInterrupted();
                    busy=false;report("畫面分析",ex);
                }
            }});
    }
    public void onDestroy(){getSharedPreferences("scan",0).edit().putBoolean("serviceReady",false).apply();mapTile.recycle();speaker.shutdown();if(review!=null)review.save();stopped=true;h.removeCallbacksAndMessages(null);hide();if(names!=null)worker.submit(names::close);worker.shutdown();super.onDestroy();}
}













