package tw.local.riftscan;
import android.graphics.Bitmap;
import android.content.Context;
import java.io.*;
final class Jungle {
 final int[][] refs=new int[2][675];
 int[][] faces;
 /** 記分板敵方 5 列頭像（不論有沒有找到重擊），聚焦模式用來叫出接近你的是誰。 */
 int[][] enemyFaces;
 Field field=new Field(); boolean nearPit; int side; int row=-1,zone=-1,prior=-1;
 long at;
 String label="";
 Jungle(Context c){
  try(DataInputStream s=new DataInputStream(c.getResources().openRawResource(R.raw.smite))){
   for(int[] r:refs)for(int i=0;i<675;i++)r[i]=s.readUnsignedByte();
  }catch(IOException e){android.util.Log.w("RiftCoach","打野重擊樣本載入失敗",e);}
 }
 static double corr(int[] a,int[] b){
  double x=0,y=0,xx=0,yy=0,xy=0,n=a.length;
  for(int i=0;i<n;i++){int u=a[i],v=b[i];x+=u;y+=v;xx+=u*u;yy+=v*v;xy+=u*v;}
  return (xy-x*y/n)/Math.sqrt(Math.max(1,(xx-x*x/n)*(yy-y*y/n)));
 }
 static int[] patch(int[] p,int w,int x,int y,double scale){
  int[] r=new int[675];int k=0;
  for(int j=-7;j<=7;j++)for(int i=-7;i<=7;i++){
   int c=p[(y+(int)Math.round(j*scale))*w+x+(int)Math.round(i*scale)];
   r[k++]=(c>>16)&255;r[k++]=(c>>8)&255;r[k++]=c&255;
  }return r;
 }
 void clear(){faces=null;row=zone=prior=-1;label="";}
 void newMatch(){clear();enemyFaces=null;}
 /** 小地圖上的敵方頭像對應記分板第幾列；認不出回傳 -1。 */
 int who(int[] p,MapAlerts.Mark m){
  int[][] all=enemyFaces;if(all==null)return -1;
  if(m.x<10||m.y<10||m.x>=MapAlerts.W-10||m.y>=MapAlerts.H-10)return -1;
  double[] best=new double[5];
  for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++){
   int[] q=patch(p,MapAlerts.W,m.x+x,m.y+y,1);
   for(int i=0;i<5;i++)best[i]=Math.max(best[i],corr(q,all[i]));
  }
  int top=0;for(int i=1;i<5;i++)if(best[i]>best[top])top=i;
  double second=0;for(int i=0;i<5;i++)if(i!=top)second=Math.max(second,best[i]);
  return best[top]>.68&&best[top]>second+.12?top:-1;
 }
 void board(Bitmap im,String report){
  Bitmap b=Bitmap.createScaledBitmap(im,1100,500,true);
  int[] p=new int[550000];b.getPixels(p,0,1100,0,0,1100,500);if(b!=im)b.recycle();
  int found=-1;int[][] all=new int[5][];
  for(int i=0;i<5;i++){
   int y=126+68*i;all[i]=patch(p,1100,594,y+12,1.65);
   double best=0;
   for(int off:new int[]{0,26})for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++){
    int[] q=patch(p,1100,552+dx,y+off+dy,1);
    for(int[] r:refs)best=Math.max(best,corr(q,r));
   }
   if(best>.82){if(found!=-1)found=-2;else if(found==-1)found=i;}
  }
  if(found==-2){clear();enemyFaces=all;label="多人重擊，打野待確認";return;}
  clear();enemyFaces=all;if(found<0){label="重擊待確認";return;}
  row=found;faces=all;String hero="待確認";
  for(String line:report.split("\n"))if(line.startsWith("敵方　")){
   String[] names=line.substring(3).split("、");if(names.length>row)hero=names[row];
  }
  label="敵方重擊｜"+(hero.equals("待確認")?"第 "+(row+1)+" 列":hero);
 }
 void track(int[] p,java.util.List<MapAlerts.Mark> foes,long now){
  nearPit=false;zone=-1;if(faces==null)return;
  int candidate=-1;
  for(MapAlerts.Mark m:foes){
   if(m.x<10||m.y<10||m.x>=MapAlerts.W-10||m.y>=MapAlerts.H-10)continue;
   double best=0,other=0;
   for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++){
    int[] q=patch(p,MapAlerts.W,m.x+x,m.y+y,1);
    for(int i=0;i<5;i++){double s=corr(q,faces[i]);if(i==row)best=Math.max(best,s);else other=Math.max(other,s);}
   }
   if(best>.68&&best>other+.12){candidate=MapAlerts.zone(m);if(candidate==prior&&now-at<3500)field.sight(m.x,m.y,candidate,now);nearPit=side!=0 && DragonPlan.near(m,side) && candidate==prior && now-at<3500;break;}
  }
  if(candidate>=0&&candidate==prior&&now-at<3500)zone=candidate;
  prior=candidate;at=now;
 }
}


