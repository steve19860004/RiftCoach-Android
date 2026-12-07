package tw.local.riftscan;
import android.content.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
final class Review {
 final SharedPreferences p;
 int start=-1,game=-1,lastSave=-100,priorDeaths=-1,seenAt=-1,lastRisk=-99,grouped,windows,miss,low,pressure,sightings,alerts,warned,lastThreat=-100,episode=-100,deaths,early,leadSum,fights,lastFight=-100;
 String threatText="";
 boolean focus,told;
 long wall;
 String hero="",detail="",tip="",lastGroup="",events="",title="",risk="",lastLane="";
 int gap=Integer.MIN_VALUE,boardAt=-1;
 Review(SharedPreferences prefs){p=prefs;}
 void log(int at,String s){events=MatchHud.time(at)+" "+s+"\n"+events;if(events.length()>1100)events=events.substring(0,1100);}
 static void archive(SharedPreferences p){
  String s=p.getString("recent","");if(s.isEmpty())return;
  SharedPreferences.Editor e=p.edit();for(int i=9;i>0;i--)e.putString("game"+i,p.getString("game"+(i-1),""));
  e.putString("game0",s).remove("recent").apply();
 }
 void board(int t,BoardStats b){
  if(t<0)return;boardAt=t;gap=b.gap;hero=b.me;detail=b.summary();tip=b.advice;
  if(!p.getBoolean("record",true))return;
  if(b.d>=0){
   if(priorDeaths>=0&&b.d>priorDeaths){
    boolean before=lastThreat>=0&&t-lastThreat<=40;if(before)warned++;
    log(t,"記分板新增 "+(b.d-priorDeaths)+" 死｜前次取樣 "+lastGroup+(seenAt>=0&&t-seenAt<45?"｜距打野露面 "+(t-seenAt)+"秒":"")+(focus?(before?"｜開記分板前 "+(t-lastThreat)+" 秒有突襲提醒":"｜開記分板前 40 秒內沒有突襲提醒"):"")+"（非死亡瞬間）");miss++;
   }
   priorDeaths=b.d;
  }
  save();
 }
 /** 聚焦模式：記下等級 2 以上的突襲提醒，之後對照死亡。 */
 void threat(int t,Focus.Threat th){
  if(t<0||th==null||th.level<2||th.kind>Focus.FIGHT)return;
  if(th.kind==Focus.FIGHT){if(t-lastFight>=20&&p.getBoolean("record",true)){fights++;log(t,"開戰提醒｜"+th.text);}lastFight=t;return;}
  if(t-lastThreat>10)episode=t;
  if(t-lastThreat>=10&&p.getBoolean("record",true)){alerts++;log(t,"突襲提醒｜"+th.text);}
  lastThreat=t;threatText=th.text;
 }
 /** 疑似陣亡（小地圖上自己的綠框消失，再出現時在基地）：對照死前 30 秒內有沒有提醒、提前幾秒。 */
 void death(int t,String zone,String around){
  if(t<0)return;deaths++;
  boolean ok=lastThreat>=0&&t-lastThreat<=30&&t>=lastThreat-1;
  if(ok){early++;int lead=Math.max(0,t-episode);leadSum+=lead;
   if(p.getBoolean("record",true))log(t,"疑似陣亡（"+zone+"）｜提前 "+lead+" 秒開始提醒：「"+threatText+"」"+(lead<4?"，提醒太晚，下次那個位置要更早退":"，回看提醒後有沒有照著退"));}
  else if(p.getBoolean("record",true))log(t,"疑似陣亡（"+zone+"）｜死前 30 秒沒有突襲提醒；"+around+"。可能從草叢或視野外來，回看當時是否單獨走進沒視野的地方");
  save();
 }
 /** 每局結束時顯示的一句話摘要。 */
 String brief(){
  if(!focus||game<0)return "";
  return "本局復盤：疑似陣亡 "+deaths+" 次"+(deaths>0?"，其中 "+early+" 次有提前提醒"+(early>0?"（平均提前 "+leadSum/early+" 秒）":""):"")+"；突襲提醒 "+alerts+" 次、開戰提醒 "+fights+" 次。詳細看助手「本局復盤」。";
 }
 void frame(int t,Field f,int left,int side,int cue,long now){
  if(t<0)return;
  if(start<0){
   start=t;title=new SimpleDateFormat("MM/dd HH:mm",Locale.TAIWAN).format(new Date());
   if(p.getBoolean("record",true)&&!p.getString("recent","").isEmpty())archive(p);
  }
  game=t;wall=System.currentTimeMillis();
  if(!p.getBoolean("record",true))return;
  if(f.group.isEmpty())lastGroup="位置待確認";else lastGroup=MatchHud.time(t)+" "+f.group;
  if(f.seen==now){if(seenAt<0||t-seenAt>12){sightings++;log(t,"打野在"+MapAlerts.ZONES[f.last]);}seenAt=t;}
  if(t-lastRisk>=15){
   if(left>0&&left<=30&&side>0&&cue==19&&!f.lane.isEmpty()){pressure++;log(t,"龍區人少且"+f.lane+"，比較回防與爭龍的收益");lastRisk=t;}else if(f.low>=2){low++;log(t,"疑似低血量 "+f.group);lastRisk=t;}
   else if(!f.lane.isEmpty()){pressure++;log(t,f.lane+"，回看守塔或換邊機會");lastRisk=t;}
   else if(side>0&&left>0&&left<=35&&cue>=19){
    windows++;if(cue==20||cue==21)grouped++;
    log(t,"龍坑剩 "+left+"秒 "+(cue==19?"敵方標記較多":cue==23?"敵打野近坑":cue==22?"視野不足":"可見友方已聚集"));lastRisk=t;
   }
  }
  if(t-lastSave>=12)save();
 }
 void save(){
  if(game<0||!p.getBoolean("record",true))return;
  lastSave=game;
  String a=low>0?"回看低血量時是否仍往前壓。":miss>0?"對照死亡增加前的站位與退路。":"對照最後一次團戰，檢查退場路線。";
  String b=windows==0?"下次指定龍坑方向，龍前開記分板。":grouped<windows?"回看龍前兵線與集合路線。":"回看先手後是否留下重擊空間。";
  String c=pressure>0?"回看邊線壓入時，守塔和換物件的取捨。":!tip.isEmpty()?tip:"打野消失後，檢查是否仍單人穿越河道。";
  String s=title+"　"+hero+"　取樣 "+MatchHud.time(start)+"–"+MatchHud.time(game)+"\n"+(detail.isEmpty()?"尚無有效記分板":detail+"（"+MatchHud.time(boardAt)+"）")+"\n打野露面 "+sightings+" 段｜龍前友方集結跡象 "+grouped+"/"+windows+" 次取樣"+(focus?"\n突襲提醒 "+alerts+" 次｜開戰提醒 "+fights+" 次｜新增死亡前有提醒 "+warned+"/"+miss+" 次"+(deaths>0?"\n疑似陣亡 "+deaths+" 次｜有提前提醒 "+early+" 次"+(early>0?"（平均提前 "+leadSum/early+" 秒）":"")+"，沒提醒 "+(deaths-early)+" 次":""):"")+"\n\n復盤三問\n1. "+a+"\n2. "+b+"\n3. "+c+"\n\n最近事件\n"+events;
  p.edit().putString("recent",s).apply();
 }
 static void show(Home h){
  SharedPreferences p=h.getSharedPreferences("scan",0);StringBuilder all=new StringBuilder();
  int games=0,kills=0,deaths=0,assists=0;java.util.regex.Pattern pattern=java.util.regex.Pattern.compile("KDA ([0-9]+)/([0-9]+)/([0-9]+)");for(int i=-1;i<9;i++){java.util.regex.Matcher m=pattern.matcher(p.getString(i<0?"recent":"game"+i,""));if(m.find()){games++;kills+=Integer.parseInt(m.group(1));deaths+=Integer.parseInt(m.group(2));assists+=Integer.parseInt(m.group(3));}}if(games>0)all.append("有戰績的 "+games+" 局｜最後取樣合計 "+kills+" 殺 "+deaths+" 死 "+assists+" 助攻（非結算）\n\n");String r=p.getString("recent","");if(!r.isEmpty())all.append(r);
  for(int i=0;i<9;i++){String v=p.getString("game"+i,"");if(!v.isEmpty())all.append("\n\n────────────\n").append(v);}
  new android.app.AlertDialog.Builder(h).setTitle("本機復盤｜依取樣推估").setMessage(all.length()==0?"尚未記錄。自動擷取時開啟記分板，可補充戰績與經濟。":all.toString()).setPositiveButton("關閉",null).setNeutralButton("清除紀錄",(d,w)->new android.app.AlertDialog.Builder(h).setMessage("刪除所有本機復盤摘要？").setNegativeButton("取消",null).setPositiveButton("刪除",(a,b)->{SharedPreferences.Editor e=p.edit().remove("recent");for(int i=0;i<10;i++)e.remove("game"+i);e.putLong("cleared",System.currentTimeMillis()).apply();}).show()).show();
 }
}

