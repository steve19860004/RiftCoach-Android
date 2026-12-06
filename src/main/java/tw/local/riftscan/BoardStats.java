package tw.local.riftscan;
import android.graphics.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.android.gms.tasks.Tasks;
import java.util.concurrent.TimeUnit;
import java.util.*;
final class BoardStats {
 int gap=Integer.MIN_VALUE,k=-1,d=-1,a=-1,team=-1,slots=-1,enemySlots=-1;
 String me="",advice="";
  static final int[][] samples={{35,35,37,47,50,39,35,34,35,38,99,166,179,129,51,34,36,85,199,157,158,216,124,37,40,146,193,64,61,195,184,53,51,183,173,43,41,163,208,70,56,196,171,41,39,155,211,73,51,183,186,49,40,158,202,64,39,148,209,80,52,179,164,49,35,87,200,184,160,196,94,51,35,39,90,149,146,95,40,65},{104,34,34,35,39,36,34,34,72,34,37,88,149,74,34,34,54,36,84,194,230,103,34,34,40,47,144,198,229,102,34,34,34,37,65,147,226,102,34,34,34,34,37,124,226,102,34,34,34,34,36,122,226,102,34,35,35,35,37,122,226,102,34,39,35,35,39,132,227,110,34,46,35,35,42,120,170,104,37,63},{34,33,37,43,42,38,34,34,34,61,133,162,168,123,48,35,43,154,184,105,158,216,113,37,61,201,165,44,77,213,144,38,43,140,141,45,98,210,108,38,34,42,43,54,178,162,50,37,33,33,49,153,188,69,35,36,33,42,139,211,117,65,66,45,35,109,213,219,197,191,151,55,35,74,101,102,102,101,74,63}};
 static int[] digit(Bitmap b,int x,int y){
  int[] out=new int[80];int n=0;
  for(int j=-1;j<=8;j++)for(int i=-1;i<=6;i++)out[n++]=Color.green(b.getPixel(x+i,y+j));
  return out;
 }
 static String fallback(Bitmap b,int row){
  int y=120+68*row;String s="";
  for(int off:new int[]{0,11,22}){
   int[] v=digit(b,322+off,y);double best=.82;int win=-1;
   for(int k=0;k<samples.length;k++){double score=Jungle.corr(v,samples[k]);if(score>best){best=score;win=k;}}
   if(win<0)return "";
   s+=(off==0?"":"/")+win;
  }return s;
 }
 static int slots(Bitmap b,int x,int y){
  int count=0;
  for(int t=0;t<6;t++){
   int rich=0;
   for(int i=3;i<18;i++)for(int j=3;j<18;j++){
    int c=b.getPixel(x+t*24+i,y+j);
    int hi=Math.max(Color.red(c),Math.max(Color.green(c),Color.blue(c)));
    if(hi>94)rich++;
   }
   if(rich>23)count++;
  }return count;
 }
 static int number(String s){
  try{return Integer.parseInt(s.replace(",","").replace(" ",""));}catch(Exception e){return -1;}
 }
 static String hero(String n){
  return switch(n){
   case "翱銳龍獸" -> "回看龍團前是否留飛行退路，星河能否封住入口。";
   case "墨菲特" -> "回看大招落點與隊友輸出距離。";
   case "娜米" -> "回看大招是否穿過狹口，水泡有沒有保住後排。";
   case "趙信" -> "檢視進場後能否用大招隔開遠端輸出。";
   case "達瑞文" -> "回看接斧落點是否把你帶進無視野區。";
   case "古拉格斯" -> "回看大招是否將目標炸離隊友的傷害範圍。";
   case "阿璃" -> "回看魅惑命中後，是否保留一段大招撤退。";
   case "李星" -> "檢查迴旋踢後隊友能否接上傷害。";
   case "達瑞斯" -> "檢查外圈回血及被動疊層時機。";
   default -> "";
  };
 }
 static BoardStats read(Names names,Bitmap im,String report)throws Exception{
  BoardStats r=new BoardStats();
  if(!report.startsWith("我的英雄："))return r;
  String[] lines=report.split("\n");r.me=lines[0].substring(5);r.advice=hero(r.me);
  if(r.advice.isEmpty()&&lines.length>3)r.advice=lines[3];
  Bitmap small=Bitmap.createScaledBitmap(im,900,409,true);int who=names.player(small);if(small!=im)small.recycle();
  Bitmap b=Bitmap.createScaledBitmap(im,1100,500,true);
  String[] fallback=new String[5];for(int i=0;i<5;i++)fallback[i]=fallback(b,i); if(who>=0&&Color.green(b.getPixel(335,124+68*who))>0){r.slots=slots(b,322,139+68*who);r.enemySlots=slots(b,742,139+68*who);}
  if(b!=im)b.recycle();
  Bitmap sheet=Bitmap.createBitmap(540,12*86,Bitmap.Config.ARGB_8888);
  Canvas canvas=new Canvas(sheet);canvas.drawColor(Color.WHITE);
  Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
  for(int i=0;i<12;i++){
   boolean gold=i<2;int row=i<2?0:(i-2)%5;
   int x=gold?(i==0?473:543):(i<7?314:734),y=gold?77:116+row*68;
   int w=gold?43:59,h=gold?14:17;
   Rect src=new Rect(x*im.getWidth()/1100,y*im.getHeight()/500,(x+w)*im.getWidth()/1100,(y+h)*im.getHeight()/500);
   canvas.drawBitmap(im,src,new Rect(12,i*86+10,12+w*4,i*86+10+h*4),paint);
  }
  int[] px=new int[sheet.getWidth()*sheet.getHeight()];sheet.getPixels(px,0,540,0,0,540,1032);
  for(int i=0;i<px.length;i++){
   int c=px[i],v=i/540<172?Color.red(c)-Color.blue(c):Math.min(Color.red(c),Color.green(c));
   int g=255-Math.min(255,Math.max(0,(v-(i/540<172?28:65))*3));px[i]=Color.rgb(g,g,g);
  }
  sheet.setPixels(px,0,540,0,0,540,1032);
  String[] data=new String[12];Arrays.fill(data,"");
  try{Text text=Tasks.await(names.ocr.process(InputImage.fromBitmap(sheet,0)),8,TimeUnit.SECONDS);
   for(Text.TextBlock block:text.getTextBlocks())for(Text.Line line:block.getLines()){
    Rect rect=line.getBoundingBox();if(rect!=null&&rect.centerY()/86<12)data[rect.centerY()/86]+=line.getText().replace(" ","").replace('／','/');
   }
  }finally{sheet.recycle();}
  if(data[0].matches("[0-9]{1,3}[.,][0-9][kK]")&&data[1].matches("[0-9]{1,3}[.,][0-9][kK]")){
   int us=number(data[0].replaceAll("[^0-9]","")),them=number(data[1].replaceAll("[^0-9]",""));
   if(us>=10&&them>=10&&us<=1500&&them<=1500)r.gap=(us-them)*100;
  }
  int kills=0;boolean full=true;
  for(int i=0;i<5;i++){
   String val=data[i+2].replace("O","0").replace("o","0").replace("l","1").replace("I","1");if(!fallback[i].isEmpty()&&!val.matches("[0-9]{1,2}/[0-9]{1,2}/[0-9]{1,2}"))val=fallback[i];if(!val.matches("\\d{1,2}/\\d{1,2}/\\d{1,2}")){full=false;continue;}
   String[] parts=val.split("/");kills+=number(parts[0]);
   if(i==who){r.k=number(parts[0]);r.d=number(parts[1]);r.a=number(parts[2]);}
  }
  if(full&&kills>=r.k+r.a&&r.k>=0)r.team=kills;
  return r;
 }
 String summary(){
  return (gap==Integer.MIN_VALUE?"經濟待確認":"團隊經濟差約 "+(gap>0?"+":"")+gap)+(k<0?"":"｜KDA "+k+"/"+d+"/"+a)+(team>0?"｜參團 "+Math.round(100f*(k+a)/team)+"%":"")+(slots<0?"":"\n裝備格估計：自己 "+slots+"、敵方同列 "+enemySlots+"（含散件）");
 }
}

