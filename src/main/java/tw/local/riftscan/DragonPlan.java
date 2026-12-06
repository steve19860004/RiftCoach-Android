package tw.local.riftscan;
import java.util.List;
final class DragonPlan {
 String text="";
 int cue=-1,said=-1;
 long spoken=-100000;
 void reset(){text="";cue=said=-1;spoken=-100000;}
 static int count(List<MapAlerts.Mark> list,int side){
  int n=0;
  for(MapAlerts.Mark m:list)if(near(m,side))n++;
  return n;
 }
 static boolean near(MapAlerts.Mark m,int side){
  double center=side==1?.318:.682;
  return Math.hypot(m.x/(double)MapAlerts.W-center,m.y/(double)MapAlerts.H-center)<.185;
 }
 void assess(int side,int left,boolean estimate,List<MapAlerts.Mark> friends,List<MapAlerts.Mark> foes,boolean jungle){
  text="";cue=-1;
  if(left<=0||left>60){said=-1;return;}
  String time=(estimate?"首龍估":"龍坑")+left+"秒";
  if(side==0){
   text=time+"｜上、下河道附近友/敵標記 "+count(friends,1)+"/"+count(foes,1)+"、"+count(friends,2)+"/"+count(foes,2)+"\n龍坑方向未指定｜先看兵線與入口視野";
   if(left>30)cue=18;
   return;
  }
  int a=count(friends,side),e=count(foes,side);
  text=time+(side==1?" 上坑":" 下坑")+"｜可見友 "+a+" 敵 "+e+" 標記\n";
  if(a>5||e>5){text+="標記異常｜人數待確認";return;}
  if(jungle){cue=23;text+="敵打野近坑｜比較封入口與等重擊";return;}
  if(e>a){cue=19;text+="強開風險高｜等支援或換邊推塔";return;}
  if(left>30){cue=18;text+="準備期｜先推鄰線或結伴布入口視野";return;}
  if(a<2||e==0){cue=22;text+="資訊不足｜探入口或等隊友，留意埋伏";return;}
  if(a==e){cue=20;text+="可見人數持平｜先消耗或保後排，核對重擊";return;}
  cue=21;text+="局部人多｜可控入口或找落單，先看血量與重擊";
 }
 int pending(long now){return cue>=0 && cue!=said && now-spoken>=12000?cue:-1;}
}
