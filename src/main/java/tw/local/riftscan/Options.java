package tw.local.riftscan;
import android.content.*;
import android.widget.*;
import android.os.*;
import android.view.*;
final class Options {
 static void toggle(Home h,LinearLayout p,String key,String title,boolean initial){
  SharedPreferences s=h.getSharedPreferences("scan",0);
  CheckBox v=new CheckBox(h);v.setText(title);v.setChecked(s.getBoolean(key,initial));
  v.setOnCheckedChangeListener((b,on)->s.edit().putBoolean(key,on).apply());p.addView(v);
 }
 static void choice(Home h,LinearLayout p,String key,String title,String[] items,int initial){
  SharedPreferences s=h.getSharedPreferences("scan",0);
  Button b=new Button(h);b.setText(title+"　"+items[s.getInt(key,initial)]);p.addView(b);
  b.setOnClickListener(v->new android.app.AlertDialog.Builder(h).setTitle(title).setSingleChoiceItems(items,s.getInt(key,initial),(d,n)->{
   s.edit().putInt(key,n).apply();b.setText(title+"　"+items[n]);d.dismiss();
  }).show());
 }
 static void slider(Home h,LinearLayout p,String key,String title,int min,int max,int def){
  SharedPreferences s=h.getSharedPreferences("scan",0);TextView t=new TextView(h);p.addView(t);t.setTextSize(16);
  SeekBar bar=new SeekBar(h);bar.setMin(min);bar.setMax(max);bar.setProgress(s.getInt(key,def));bar.setContentDescription(title);
  t.setText(title+"　"+bar.getProgress());p.addView(bar,-1,-2);
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar v,int n,boolean user){s.edit().putInt(key,n).apply();t.setText(title+"　"+n);}
   public void onStartTrackingTouch(SeekBar v){} public void onStopTrackingTouch(SeekBar v){}
  });
 }
 static void add(Home h,LinearLayout p){
  toggle(h,p,"focus","只看我的英雄（聚焦模式）",true);
  h.label(p,"聚焦模式只提醒跟你有關的事：敵人往你接近、附近敵人消失、打野往你這邊、附近敵多友少。全圖紅點、別路動向、隊友復活、經濟差等提醒都會關掉；龍團分析只在你靠近龍坑時出現。提醒會直接說往哪退或怎麼支援；中級以上提醒會播語音（手機內建中文語音，沒有時改播「注意附近」），同類有冷卻。關掉就回到原本的全圖提醒。",14);
  toggle(h,p,"radar","浮窗小雷達：敵人位置、推估位置與撤退箭頭",true);
  toggle(h,p,"timing","龍／巴龍提早移動提醒",true);
  toggle(h,p,"flashButton","「閃」按鈕：交閃現後點一下，冷卻好了語音提醒",true);
  slider(h,p,"flashCd","閃現冷卻秒數（裝備或符文減冷卻時調低）",60,300,150);
  toggle(h,p,"endSummary","每局結束顯示一句話復盤",true);
  toggle(h,p,"enemyFlash","敵方閃現計時：開記分板時量反灰扇形，好了語音提醒",true);
  slider(h,p,"summonerHaste","敵方召喚師技能急速（讀不到裝備時的預設）",0,50,0);
  h.label(p,"小雷達以你為中心：紅點是看得到的敵人、紅色虛線圈是消失敵人推估現在的位置、綠色箭頭是建議撤退方向、黃色是隊友開戰的地方。「閃」按鈕可以拖到不擋操作的位置；交閃現後點一下開始倒數，3 秒內再點一下取消。本 App 只看畫面並提醒，不會替你操作或施放技能。",14);
  choice(h,p,"style","顯示模式",new String[]{"戰術","極簡","純語音"},0);
  Button cases=new Button(h);cases.setText("個人戰例｜前後小地圖與相似對局");cases.setOnClickListener(v->Coach.show(h));p.addView(cases);
  h.label(p,"戰例會比較 6–12 秒內的站位變化。標記有利或失利後，同英雄、同階段累積至少 3 場相似對局就會顯示比較。最多保留 100 段。",14);
  Button review=new Button(h);review.setText("本局復盤與歷史紀錄");p.addView(review);review.setOnClickListener(v->Review.show(h));
  Button health=new Button(h);health.setText("檢查服務與辨識速度");p.addView(health);
  health.setOnClickListener(v->{SharedPreferences s=h.getSharedPreferences("scan",0);
   long age=(System.currentTimeMillis()-s.getLong("pulse",0))/1000;
   new android.app.AlertDialog.Builder(h).setTitle("裝置狀態").setMessage((age>=0&&age<12?"服務有回應":"尚未收到近期服務訊號")+"\n"+s.getString("status","等待遊戲畫面")+"\n"+s.getString("lastAlert","暫無突襲快報")+"\n最近一次地圖處理 "+s.getLong("lag",0)+" 毫秒（含擷取）\n擷取失敗累計 "+s.getInt("errors",0)+" 次"+"\n"+s.getString("captureHealth","等待截圖診斷")+"\n"+s.getString("minimapTiming","等待小地圖處理")+"\n畫面階段 "+FrameState.diagnosticLabel(s.getString("frameState","OUTSIDE"))+"｜成功 "+s.getInt("captureSuccess",0)+" 次｜過期 "+s.getInt("staleFrames",0)+" 張"+"\n服務狀態 "+(s.getBoolean("serviceReady",false)?"已啟動":"未啟動")+(s.getInt("crashes",0)>0?"\n分析錯誤累計 "+s.getInt("crashes",0)+" 次\n最近錯誤："+s.getString("lastError",""):"")).setPositiveButton("關閉",null).show();});
  choice(h,p,"speed","效能",new String[]{"省電","平衡","高效能"},1);
  toggle(h,p,"urgent","突襲快報｜新紅點優先播報，可能誤報",true); Button alarm=new Button(h);alarm.setText("試聽附近警報");alarm.setOnClickListener(v->h.preview.play(h,26));p.addView(alarm); toggle(h,p,"locked","鎖定浮窗並讓觸控穿透",false);
  toggle(h,p,"fade","平時淡出，風險升高時恢復顯示",true);
  toggle(h,p,"record","本機紀錄：最近 10 局摘要與戰例",true);
  toggle(h,p,"maps30","戰例保留小地圖縮圖（最多回看 30 秒）",true); slider(h,p,"font","字體大小",10,22,13);slider(h,p,"width","浮窗最大寬度",140,520,380);
  h.label(p,"純語音需開啟語音與自動擷取。鎖定或純語音時，請在助手指定龍坑方向。未開擷取時保留手動計時操作。",14);
 }
 static int delay(SharedPreferences s,PowerManager pm,boolean active){
  int base=new int[]{1550,950,650}[s.getInt("speed",1)];
  if(!active)base=Math.min(2700,base+850);
  return pm.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_MODERATE||pm.isPowerSaveMode()?Math.max(base,2300):base;
 }
}



