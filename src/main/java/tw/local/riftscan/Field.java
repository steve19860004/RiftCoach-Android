package tw.local.riftscan;
import java.util.*;
final class Field {
 int last=-1,x,y,dx,dy,sideCount,allies,enemies,low,dead,health=-1;
 long seen=-1,previous,pressureAt;
 String lane="",pending="",group="";
 void sight(int xx,int yy,int z,long now){
  if(seen>=0&&now-seen<3600){dx=xx-x;dy=yy-y;}else{dx=dy=0;}
  x=xx;y=yy;last=z;seen=now;
 }
 String route(long now){
  if(seen<0||now-seen>14000)return "";
  long age=(now-seen)/1000;
  String area=MapAlerts.ZONES[last];
  if(age<2)return "打野現身 "+area;
  String move="";
  if(age<=7&&dx*dx+dy*dy>=16&&dx*dx+dy*dy<=900){
   int xx=Math.min(277,Math.max(0,x+dx*3)),yy=Math.min(281,Math.max(0,y+dy*3));
   int to=MapAlerts.zone(new MapAlerts.Mark(xx,yy,1));
   if(to!=last)move="，可能往"+MapAlerts.ZONES[to];
  }
  return "打野上次在"+area+" "+age+"秒前"+move;
 }
 static int red(int c){return c>>16&255;}
 static int green(int c){return c>>8&255;}
 static int blue(int c){return c&255;}
 void hud(int[] p){
  dead=0;health=-1;
  for(int i=0;i<4;i++){
   int reds=0;
   for(int y=19;y<=32;y++)for(int x=192+i*28;x<205+i*28;x++){
    int c=p[y*900+x];if(red(c)>140&&red(c)>green(c)*2&&red(c)>blue(c)*1.6)reds++;
   }
   if(reds>=5)dead++;
  }
  int best=0;
  for(int y=148;y<173;y++){
   int run=0,gap=0;
   for(int x=425;x<498;x++){
    int c=p[y*900+x];
    if(green(c)>85&&green(c)>red(c)*1.24&&green(c)>blue(c)*1.35){run++;gap=0;}
    else if(run>0&&gap<2){run++;gap++;}else{run=0;gap=0;}
    if(gap==0&&run>=8&&x-run>=421&&x-run<=435)best=Math.max(best,run);
   }
  }
  if(best>0)health=Math.min(100,best*100/58);
  low=health>=0&&health<35?Math.min(3,low+1):0;
 }
 final boolean[] visited=new boolean[278*282]; final int[] queue=new int[256]; void wave(int[] p,long now){
  int[] dots=new int[3];Arrays.fill(visited,false);
  for(int y=10;y<272;y++)for(int x=10;x<268;x++){
   int start=y*278+x;if(visited[start]||!dot(p[start]))continue;
   int n=1,l=0,minX=x,maxX=x,minY=y,maxY=y;queue[0]=start;visited[start]=true;
   while(l<n&&n<250){
    int pos=queue[l++],xx=pos%278,yy=pos/278;
    minX=Math.min(minX,xx);maxX=Math.max(maxX,xx);minY=Math.min(minY,yy);maxY=Math.max(maxY,yy);
    if(xx<1||xx>=277||yy<1||yy>=281)continue;
    for(int j=0;j<4;j++){int u=pos+(j==0?1:j==1?-1:j==2?278:-278);if(!visited[u]&&dot(p[u])){queue[n++]=u;visited[u]=true;}}
   }
   int z=MapAlerts.zone(new MapAlerts.Mark(x,y,1));
   if(n>=5&&n<=42&&maxX-minX<=7&&maxY-minY<=7&&z<3&&y-x>20)dots[z]++;
  }
  String s="";for(int i=0;i<3;i++)if(dots[i]>=3){s=MapAlerts.ZONES[i]+"疑似兵線壓入";break;}
  if(!s.isEmpty()&&s.equals(pending)){lane=s;pressureAt=now;}pending=s;
  if(now-pressureAt>5000)lane="";
 }
 static boolean dot(int c){return red(c)>145&&red(c)>green(c)*1.6&&red(c)>blue(c)*1.65;}
 void position(List<MapAlerts.Mark> friends,List<MapAlerts.Mark> foes){
  allies=friends.size();enemies=foes.size();int score=0;group="";
  for(MapAlerts.Mark m:foes){
   int a=0,e=0;for(MapAlerts.Mark f:friends)if(m.distance(f)<4096)a++;
   for(MapAlerts.Mark f:foes)if(m.distance(f)<4096)e++;
   if(e+a>score){score=e+a;group=MapAlerts.ZONES[MapAlerts.zone(m)]+" 友"+a+"敵"+e;}
  }
 }
}


