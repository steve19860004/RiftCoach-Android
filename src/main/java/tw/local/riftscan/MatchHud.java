package tw.local.riftscan;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.util.*;

/** iQOO HUD digit templates and confirmed game-time observations. */
class MatchHud {
    final int[] labels;
    final float[][] samples;
    final double[] kernel=new double[19];
    int previous=-1,confirmed=-1;
    long previousAt,confirmedAt;
    final int[] pitDue={-1,-1};
    String roleTip="";
    MatchHud(Context context)throws IOException{
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(context.getAssets().open("digits.bin")))){
            int n=in.readInt();labels=new int[n];samples=new float[n][180];
            for(int i=0;i<n;i++){labels[i]=in.readUnsignedByte();for(int j=0;j<180;j++)samples[i][j]=in.readFloat();}
        }
        double sum=0;
        for(int i=0;i<19;i++){kernel[i]=Math.exp(-Math.pow(i-9,2)/(2*2.4*2.4));sum+=kernel[i];}
        for(int i=0;i<19;i++)kernel[i]/=sum;
    }
    int readClock(Bitmap frame){
        int w=frame.getWidth(),h=frame.getHeight();
        if(!Names.aspect(frame))return -1;
        int x=Math.round(w*1780f/2376),y=Math.round(h*39f/1080);
        Bitmap crop=Bitmap.createBitmap(frame,x,y,Math.round(w*1855f/2376)-x,Math.round(h*71f/1080)-y);
        Bitmap tiny=Bitmap.createScaledBitmap(crop,75,32,true);
        int result=digits(tiny);if(crop!=tiny)tiny.recycle();crop.recycle();return result;
    }
    int reflect(int i,int n){return i<0?-i:i>=n?2*n-2-i:i;}
    int digits(Bitmap src){
        double[][] light=new double[32][75],horizontal=new double[32][75];
        for(int y=0;y<32;y++)for(int x=0;x<75;x++){
            int c=src.getPixel(x,y);light[y][x]=Math.min(Color.red(c),Math.min(Color.green(c),Color.blue(c)));
        }
        for(int y=0;y<32;y++)for(int x=0;x<75;x++)for(int k=-9;k<=9;k++)
            horizontal[y][x]+=kernel[k+9]*light[y][reflect(x+k,75)];
        int value=0;
        for(int offset:new int[]{11,22,40,51}){
            double[] v=new double[180];double mean=0,norm=0;
            for(int j=0;j<v.length;j++){
                int y=10+j/12,x=offset+j%12;double blurred=0;
                for(int k=-9;k<=9;k++)blurred+=kernel[k+9]*horizontal[reflect(y+k,32)][x];
                v[j]=light[y][x]-blurred;mean+=v[j]/180;
            }
            for(int j=0;j<v.length;j++){v[j]-=mean;norm+=v[j]*v[j];}
            norm=Math.sqrt(norm);if(norm<1)return -1;
            double[] scores=new double[10];Arrays.fill(scores,-1);
            for(int i=0;i<labels.length;i++){
                double dot=0;for(int j=0;j<v.length;j++)dot+=samples[i][j]*v[j];
                scores[labels[i]]=Math.max(scores[labels[i]],dot/norm);
            }
            int digit=0;for(int i=1;i<10;i++)if(scores[i]>scores[digit])digit=i;
            if(scores[digit]<.70)return -1;
            for(int i=0;i<10;i++)if(i!=digit&&scores[digit]-scores[i]<.025)return -1;
            value=value*10+digit;
        }
        return value%100>=60?-1:value/100*60+value%100;
    }
    boolean observe(int value,long now){
        if(value<0)return false;
        int delta=value-previous;double elapsed=(now-previousAt)/1000.;
        boolean consistent=previous>=0&&delta>0&&elapsed<=9&&Math.abs(delta-elapsed)<2.5;
        boolean newMatch=false;
        if(consistent){
            newMatch=confirmed>=0 && (value<confirmed-2 || (now-confirmedAt>30000 && value<120 && confirmed+(now-confirmedAt)/1000-value>20));
            if(newMatch){Arrays.fill(pitDue,-1);roleTip="";}
            confirmed=value;confirmedAt=now;
        }
        if(value==previous && value==confirmed && now-previousAt<=2500)confirmedAt=now;
        previous=value;previousAt=now;return newMatch;
    }
    int current(long now){return confirmed<0||now-confirmedAt>8000?-1:confirmed+(int)((now-confirmedAt)/1000);}
    static String time(int sec){return String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);}
    int boardTime(int raw,long frameAt){
        int estimated=current(frameAt);
        if(estimated<0)return -1;
        if(raw>=0 && Math.abs(raw-estimated)<=1)return raw;
        return raw<0 && frameAt-confirmedAt<=2000?estimated:-1;
    }
    void sync(int game,int[] remaining){
        if(game<0)return;
        for(int i=0;i<2;i++){
            if(remaining[i]>0)pitDue[i]=game+remaining[i];
            else if(pitDue[i]<=game)pitDue[i]=-1;
        }
    }
    int until(int pit,int game){
        if(game<0)return -1;
        if(pitDue[pit]>game)return pitDue[pit]-game;
        return game<360?360-game:-1;
    }
    String nearRiver(int game,boolean dragonSide){
        int seconds=until(dragonSide?0:1,game);
        return seconds>0&&seconds<=60?(dragonSide?"龍坑約 ":"巴龍坑約 ")+seconds+" 秒":"";
    }
    String imminent(int game){
        int dragon=until(0,game),baron=until(1,game);
        if(dragon>0&&dragon<=60&&(baron<1||dragon<=baron))return "龍坑約 "+dragon+" 秒";
        return baron>0&&baron<=60?"巴龍坑約 "+baron+" 秒":"";
    }
    String message(long now){return messageAt(current(now));}
    /** 聚焦模式用的一行倒數。 */
    String brief(int game){
        if(game<0)return "";
        int dragon=until(0,game);String s=dragon>0?"龍 "+time(dragon)+(pitDue[0]>game?"":"（估）"):"";
        if(pitDue[1]>game)s+=(s.isEmpty()?"":"　")+"巴龍 "+time(pitDue[1]-game);
        return s;
    }
    String messageAt(int game){if(game<0)return "大型物件｜等待對局時鐘";
        String[] firstNames={"元素龍","預示者","巴龍","遠古龍"};
        int[] firstTimes={360,360,660,1140};
        TreeMap<Integer,List<String>> deadlines=new TreeMap<>();
        for(int i=0;i<2;i++){
            if(pitDue[i]<=game)continue;
            deadlines.computeIfAbsent(pitDue[i],key->new ArrayList<>()).add(i==0?"龍坑":"巴龍坑");
        }
        for(int i=0;i<4;i++){
            int pit=(i==0||i==3)?0:1;
            if(firstTimes[i]<game||pitDue[pit]>=game)continue;
            deadlines.computeIfAbsent(firstTimes[i],key->new ArrayList<>()).add(firstNames[i]+"（首生估計）");
        }
        if(deadlines.isEmpty())return "兩坑狀態待確認｜開記分板更新倒數\n"+(roleTip.isEmpty()?"先確認物件與河道視野，再決定集合。":roleTip);
        int due=deadlines.firstKey(),left=due-game;
        String label=String.join("／",deadlines.get(due)).replace("（首生估計）／","／");
        String tip=left<=10?"隊友還沒到齊就先守入口，避免單人進坑。":left<=30?"確認己方打野與重擊，從有視野的一側集合。":left<=60?"先推鄰近兵線，和隊友一起布河道視野。":left<=90?"需要補裝可趁這波回城，再往物件側靠。":roleTip.isEmpty()?"整理兵線，先看隊友在哪一側能支援。":roleTip;
        String unknown=game>=360&&pitDue[0]<=game?"　龍坑待確認":"";
        if(pitDue[0]>game && pitDue[1]>game)
            return "記分板｜龍坑 "+time(pitDue[0]-game)+"　巴龍坑 "+time(pitDue[1]-game)+"\n"+tip;
        return label+"　"+time(left)+unknown+"\n"+tip;
    }
}
