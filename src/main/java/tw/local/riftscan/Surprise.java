package tw.local.riftscan;
import java.util.*;
final class Surprise {
 boolean wasNear;long lastNear=-10000;int zone=-1;long until,last=-10000,prior=-10000;boolean close;
 List<MapAlerts.Mark> prev=new ArrayList<>();
 final long[] next=new long[9];
 void clear(){wasNear=false;prev=new ArrayList<>();until=0;prior=-10000;zone=-1;}
 boolean scan(List<MapAlerts.Mark> red,int[] p,long now){
  boolean fresh=now-prior<=4000;
  int best=-1;MapAlerts.Mark candidate=null;boolean near=false,anyNear=false;
  for(MapAlerts.Mark m:red){
   int z=MapAlerts.zone(m);if(z>=7)continue;
   boolean seen=false;for(MapAlerts.Mark v:prev)if(v.distance(m)<32*32){seen=true;break;}
   
   boolean nearby=greenRing(p,m);
   anyNear|=nearby;if(nearby){if((wasNear&&fresh)||now-lastNear<3000)continue;}else if(now<next[z]||seen||!fresh||m.score<21)continue;
   int rank=m.score+(nearby?30:0);
   if(rank>best){best=rank;candidate=m;near=nearby;}
  }
  if(candidate==null){wasNear=anyNear;prior=now;prev=red;return false;}if(now-last<(near?650:1500))return false;wasNear=anyNear;if(near)lastNear=now;
  prior=now;prev=red;last=now;zone=MapAlerts.zone(candidate);close=near;until=now+2200;next[zone]=now+3500;return true;
 }
 static boolean greenRing(int[] p,MapAlerts.Mark m){
  for(int y=Math.max(0,m.y-78);y<=Math.min(281,m.y+78);y+=2)
   for(int x=Math.max(0,m.x-78);x<=Math.min(277,m.x+78);x+=2){
    int d=(x-m.x)*(x-m.x)+(y-m.y)*(y-m.y);if(d>78*78||d<15*15)continue;
    int hits=0;
    for(int k=0;k<16;k++){
     if(hits+16-k<9)break;
     for(int r=12;r<=16;r++){
      int xx=x+offset[k][r-12][0],yy=y+offset[k][r-12][1];if(xx<0||yy<0||xx>=278||yy>=282)continue;
      int c=p[yy*278+xx],g=(c>>8)&255;
      if(g>100&&g>(c&255)*1.5&&g>(c>>16&255)*1.22){hits++;break;}
     }
    }
    if(hits>=9)return true;
   }
  return false;
 }
 static final int[][][] offset=new int[16][5][2];
 static{for(int i=0;i<16;i++)for(int r=12;r<=16;r++){offset[i][r-12][0]=(int)Math.round(r*Math.cos(i*Math.PI/8));offset[i][r-12][1]=(int)Math.round(r*Math.sin(i*Math.PI/8));}}
}

