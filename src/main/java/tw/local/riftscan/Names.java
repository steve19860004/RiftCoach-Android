package tw.local.riftscan;

import android.content.Context;
import android.graphics.*;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import org.json.JSONObject;
import java.io.*;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

class Names implements AutoCloseable {
    final JSONObject roles;
    final Bitmap close,tab,vs;
    final TextRecognizer ocr=TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
    static final int[] rows={113,168,224,280,335};
    Names(Context c)throws Exception{
        try(InputStream in=c.getAssets().open("roles.json");java.util.Scanner scanner=new java.util.Scanner(in,"UTF-8")){
            roles=new JSONObject(scanner.useDelimiter("\\A").next());
        }
        close=asset(c,"close_anchor.png");tab=asset(c,"tab_anchor.png");vs=asset(c,"vs.png");
    }
    static Bitmap asset(Context c,String file)throws IOException{try(InputStream in=c.getAssets().open(file)){return BitmapFactory.decodeStream(in);}}
    static boolean aspect(Bitmap b){return ScreenLayout.supported(b.getWidth(),b.getHeight());}
    static int gray(int c){return (77*Color.red(c)+150*Color.green(c)+29*Color.blue(c))>>8;}
    static double corr(Bitmap small,Bitmap ref,int x,int y){
        double a=0,b=0,aa=0,bb=0,ab=0;int n=ref.getWidth()*ref.getHeight();
        for(int j=0;j<ref.getHeight();j++)for(int i=0;i<ref.getWidth();i++){
            int v=gray(small.getPixel(x+i,y+j)),u=gray(ref.getPixel(i,j));
            a+=v;b+=u;aa+=v*v;bb+=u*u;ab+=v*u;
        }
        return (n*ab-a*b)/Math.sqrt(Math.max(1,(n*aa-a*a)*(n*bb-b*b)));
    }
    boolean board(Bitmap small){return corr(small,close,786,47)>.65 && corr(small,tab,784,154)>.65;}
    boolean hud(Bitmap small){return corr(small,vs,679,6)>.82;}
    int player(Bitmap small){
        double best=-999,second=-999;int who=-1;
        for(int i=0;i<5;i++){
            int[] med=new int[3];int k=0;
            for(int x:new int[]{94,210,248}){
                int[] dif=new int[144];int n=0;
                for(int dy=-10;dy<8;dy++)for(int dx=0;dx<8;dx++){
                    int c=small.getPixel(x+dx,rows[i]+dy);dif[n++]=Color.blue(c)-Color.red(c);}
                Arrays.sort(dif);med[k++]=dif[72];
            }
            Arrays.sort(med);int score=med[1];
            if(score>best){second=best;best=score;who=i;}else second=Math.max(second,score);
        }
        return best>=30 && best-second>=18?who:-1;
    }
    int[] readPits(Bitmap im)throws Exception{
        int[] remaining={-1,-1};
        Bitmap sheet=Bitmap.createBitmap(300,170,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(sheet);canvas.drawColor(Color.WHITE);
        Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG);
        try{
            float sx=im.getWidth()/900f,sy=im.getHeight()/409f;
            int[] pitOfRow={-1,-1};
            for(int i=0;i<2;i++){
                int purple=0,amber=0;
                for(int yy=Math.round((44+i*17)*sy);yy<Math.round((53+i*17)*sy);yy++)
                    for(int xx=Math.round(98*sx);xx<Math.round(109*sx);xx++){
                        int c=im.getPixel(xx,yy),r=Color.red(c),g=Color.green(c),b=Color.blue(c);
                        if(r>85&&b>g+35&&r>g+25)purple++;
                        if(r>90&&r>g+15&&g>b+14)amber++;
                    }
                int minimum=Math.max(4,Math.round(2*sx*sy));
                if(amber>=minimum&&amber>purple*2)pitOfRow[i]=0;
                if(purple>=minimum&&purple>amber*2)pitOfRow[i]=1;
                int x=Math.round(109*sx),y=Math.round((42+i*17)*sy);
                int w=Math.round(140*sx)-x,h=Math.round((54+i*17)*sy)-y;
                int[] pixels=new int[w*h];im.getPixels(pixels,0,w,x,y,w,h);
                for(int j=0;j<pixels.length;j++){
                    int c=pixels[j],v=Math.max(0,Math.min(255,(Color.red(c)-Color.blue(c)-12)*3));
                    pixels[j]=Color.rgb(255-v,255-v,255-v);
                }
                Bitmap tile=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
                canvas.drawBitmap(tile,null,new Rect(15,10+i*82,170,70+i*82),brush);tile.recycle();
            }
            Text text=Tasks.await(ocr.process(InputImage.fromBitmap(sheet,0)),10,TimeUnit.SECONDS);
            for(Text.TextBlock block:text.getTextBlocks())for(Text.Line line:block.getLines()){
                Rect box=line.getBoundingBox();if(box==null)continue;
                String value=line.getText().replaceAll("\\s+","").replace('：',':');
                if(!value.matches("[0-9]{1,2}:[0-5][0-9]"))continue;
                String[] parts=value.split(":");int secs=Integer.parseInt(parts[0])*60+Integer.parseInt(parts[1]);
                int pit=pitOfRow[box.centerY()<83?0:1];
                if(pit>=0&&secs>0&&secs<=20*60)remaining[pit]=secs;
            }
            return remaining;
        }finally{sheet.recycle();}
    }

    String read(Bitmap im)throws Exception{
        if(!aspect(im))return "請使用完整橫向記分板截圖（支援 4:3 至 3:1）。";
        Bitmap small=Bitmap.createScaledBitmap(im,900,409,true);
        boolean ok=board(small);int who=player(small);if(small!=im)small.recycle();
        if(!ok)return "未確認記分板，請打開完整的雙方列表。";
        Bitmap sheet=Bitmap.createBitmap(380,800,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(sheet);canvas.drawColor(Color.WHITE);
        Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
        float sx=im.getWidth()/900f,sy=im.getHeight()/409f;
        for(int i=0;i<10;i++){
            int x=i<5?165:508,y=rows[i%5];
            int left=Math.round(x*sx),top=Math.round((y-5)*sy);
            int w=Math.round((x+83)*sx)-left,h=Math.round((y+6)*sy)-top;
            int[] pix=new int[w*h],hist=new int[256];im.getPixels(pix,0,w,left,top,w,h);
            for(int j=0;j<pix.length;j++){pix[j]=gray(pix[j]);hist[pix[j]]++;}
            int sum=0,lo=0,hi=255;
            for(int j=0;j<256;j++){sum+=hist[j];if(sum<pix.length*.30)lo=j;if(sum>=pix.length*.97){hi=j;break;}}
            for(int j=0;j<pix.length;j++){int g=255-Math.max(0,Math.min(255,(pix[j]-lo)*255/Math.max(12,hi-lo)));pix[j]=Color.rgb(g,g,g);}
            Bitmap line=Bitmap.createBitmap(pix,w,h,Bitmap.Config.ARGB_8888);
            canvas.drawBitmap(line,null,new Rect(12,i*80+18,344,i*80+62),paint);line.recycle();
        }
        Text text;
        try{text=Tasks.await(ocr.process(InputImage.fromBitmap(sheet,0)),15,TimeUnit.SECONDS);}finally{sheet.recycle();}
        String[] heroes=new String[10];Arrays.fill(heroes,"待確認");
        for(Text.TextBlock block:text.getTextBlocks())for(Text.Line line:block.getLines()){
            Rect r=line.getBoundingBox();if(r==null)continue;
            int i=r.centerY()/80;String name=line.getText().replaceAll("\\s+","");
            if(i>=0 && i<10 && roles.has(name))heroes[i]=name;
        }
        String me=who>=0?heroes[who]:"待確認";
        StringBuilder out=new StringBuilder("我的英雄："+me);
        for(int i=0;i<10;i++){
            if(i%5==0)out.append(i==0?"\n我方　":"\n敵方　");else out.append("、");
            out.append(heroes[i]);
        }
        if(roles.has(me)){
            String role=roles.getJSONArray(me).optString(0);
            String advice=switch(role){
                case "marksman" -> "保持前排掩護，先打最近的安全目標。";
                case "assassin" -> "進場前先留退路，等敵方交出控制再切入。";
                case "mage" -> "站在有視野的一側，留控制防止敵人突進。";
                case "support" -> "和隊友一起布視野，保留關鍵技能保護輸出。";
                case "tank" -> "先確認隊友能跟上，再帶隊進河道。";
                default -> "先確認兵線與後排位置，再決定是否進場。";};
            out.append("\n").append(me).append("｜").append(advice);
            if(roles.has(heroes[who+5]))out.append("\n").append(matchup(me,heroes[who+5]));
        }
        return out.toString();
    }
    String matchup(String me,String foe)throws Exception{
        String tip=switch(foe){
            case "布里茨","瑟雷西","納帝魯斯" -> "用兵線擋鉤；前排小兵快倒時先側移。";
            case "達瑞斯" -> "別讓他連續疊被動；短換血後拉開。";
            case "凱特琳" -> "別站在夾子和牆之間；補刀後撤出她的射程。";
            case "燼" -> "第四發前先退，等他換彈再補刀。";
            case "阿璃" -> "保留小兵擋魅惑，再找換血機會。";
            case "墨菲特" -> "和隊友錯開站位，別讓大招同時命中兩人。";
            default -> switch(roles.getJSONArray(foe).optString(0)){
                case "mage" -> "橫向走位，等主要消耗技落空再補刀。";
                case "assassin" -> "留控制或位移應對突進，兵線靠己側再換血。";
                case "marksman" -> "留意補刀時的射程差，避免白吃普攻。";
                case "tank","fighter" -> "先看兵量與退路，別在敵方兵線打長換血。";
                default -> "確認對方控制技能交出後，再和搭檔一起換血。";};
        };
        return me+"若對線"+foe+"｜"+tip;
    }
    /** 聚焦模式：對「我的英雄」威脅最高的兩個敵人，各附一句應對。 */
    String threats(String me,String[] enemies){
        try{
            if(!roles.has(me))return "";
            String[] foeRoles=new String[enemies.length];
            for(int i=0;i<enemies.length;i++)foeRoles[i]=roles.has(enemies[i])?roles.getJSONArray(enemies[i]).optString(0):"";
            StringBuilder out=new StringBuilder();
            for(String foe:Focus.rank(roles.getJSONArray(me).optString(0),enemies,foeRoles)){
                if(!roles.has(foe))continue;
                out.append(out.length()==0?"注意 ":"\n注意 ").append(matchup(me,foe).replace(me+"若對線",""));
            }
            return out.toString();
        }catch(Exception e){return "";}
    }
    /** Parses existing scoreboard OCR output; never invents a role for an unrecognized hero. */
    String composition(String boardReport){
        if(boardReport==null)return "";
        String[] lines=boardReport.split("\\n");
        String[] ally=null,enemy=null;
        for(String line:lines){
            if(line.startsWith("我方　"))ally=line.substring(3).split("、",-1);
            if(line.startsWith("敵方　"))enemy=line.substring(3).split("、",-1);
        }
        if(ally==null||enemy==null)return "";
        String[] ar=new String[5],er=new String[5];
        if(ally.length!=5||enemy.length!=5)return "";
        for(int i=0;i<5;i++){
            ar[i]=roleOf(ally[i]);er[i]=roleOf(enemy[i]);
        }
        return TeamComposition.analyze(ar,er).text;
    }
    String roleOf(String champion){
        if(champion==null||!roles.has(champion))return "";
        return roles.optJSONArray(champion)==null?"":roles.optJSONArray(champion).optString(0,"");
    }
    public void close(){ocr.close();close.recycle();tab.recycle();vs.recycle();}
}

