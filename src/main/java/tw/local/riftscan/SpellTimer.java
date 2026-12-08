package tw.local.riftscan;

/**
 * 敵方閃現計時：開記分板時，量敵方召喚師技能圖示「反灰扇形」佔整圈幾成，
 * 剩餘秒數 = 反灰比例 × 閃現總冷卻（150 秒 × 100 ÷（100 + 召喚師技能急速））。
 * 關掉記分板後繼續倒數，好了語音提醒。記分板看不到大招冷卻，所以大招不計。
 * 只看畫面並提醒，不做任何自動操作。座標以 1100 × 500 的記分板為準（與 Jungle 相同）。
 */
final class SpellTimer {
    static final int FLASH_CD=150;
    /** 敵方 5 列召喚師技能圖示中心：x = 552，上格 y = 126 + 68 × 列，下格再 +26（2026-12-07 實機記分板截圖確認）。 */
    static final int X=552,Y0=126,ROW=68,SLOT=26,R=10;
    static final int BINS=36;

    /** 閃現樣本（15 × 15 × 3，與重擊樣本同格式）；沒有樣本時無法辨識哪一格是閃現。 */
    int[] flashRef;
    int haste;
    /** 各列閃現好的時間（毫秒，0 = 好了或沒在計，-1 = 這列沒認到閃現）。 */
    final long[] readyAt={-1,-1,-1,-1,-1};
    final boolean[] said=new boolean[5];
    /** 兩次開記分板量到的扇形變化 ÷ 經過時間＝實際轉速，反推這個人真正的閃現總冷卻（秒，0 = 還沒量到）。 */
    final double[] measured=new double[5],lastF={-1,-1,-1,-1,-1};
    final long[] lastAt=new long[5];
    /** Require two consecutive unexpected increases before declaring a new cooldown cycle. */
    final int[] pendingCycle=new int[5];
    /** 每列閃現在上格（0）還是下格（1）；一局內不會變，認到一次就記住。 */
    final int[] slotOf={-1,-1,-1,-1,-1};
    String[] names=new String[5];

    void newMatch(){java.util.Arrays.fill(readyAt,-1);java.util.Arrays.fill(measured,0);java.util.Arrays.fill(lastF,-1);java.util.Arrays.fill(pendingCycle,0);java.util.Arrays.fill(slotOf,-1);java.util.Arrays.fill(said,false);names=new String[5];}
    boolean ready(){return flashRef!=null;}
    int total(){return Math.round(FLASH_CD*100f/(100+Math.max(0,haste)));}
    /** 這一列的總冷卻：量得到轉速就用轉速，否則用 150 秒套召喚師技能急速。 */
    double total(int row){return measured[row]>0?measured[row]:total();}

    /**
     * 量一個圓形圖示的反灰比例：從 12 點鐘起分 36 格，取半徑 35%～85% 的平均飽和度，
     * 比圖示最鮮豔那幾格明顯灰的格子算反灰；反灰區必須連著 12 點鐘（倒數扇形的起點）。
     * 回傳 0～1；圖示整個讀不到時回傳 -1。
     */
    static double sweep(int[] p,int w,int cx,int cy,int r){
        double[] sat=new double[BINS];int h=p.length/w;
        for(int b=0;b<BINS;b++){
            double a=(b+.5)*2*Math.PI/BINS,s=0;int n=0;
            for(double rr=r*.35;rr<=r*.85;rr+=.75){
                int x=(int)Math.round(cx+rr*Math.sin(a)),y=(int)Math.round(cy-rr*Math.cos(a));
                if(x<0||y<0||x>=w||y>=h)continue;
                int c=p[y*w+x],R=(c>>16)&255,G=(c>>8)&255,B=c&255;
                int hi=Math.max(R,Math.max(G,B)),lo=Math.min(R,Math.min(G,B));
                s+=hi<16?0:(hi-lo)/(double)hi;n++;
            }
            if(n==0)return -1;
            sat[b]=s/n;
        }
        double[] sorted=sat.clone();java.util.Arrays.sort(sorted);
        double top=sorted[BINS-2],low=sorted[0];
        if(top<.10)return low<.10?1:-1;          // 整個都灰：剛交
        double cut=Math.max(.08,top*.45);
        boolean[] grey=new boolean[BINS];int count=0;
        for(int b=0;b<BINS;b++){grey[b]=sat[b]<cut;if(grey[b])count++;}
        if(count==0)return 0;
        if(count==BINS)return 1;
        // 反灰區連著 12 點鐘：從第 0 格往後或從最後一格往前數
        int fwd=0;while(fwd<BINS&&grey[fwd])fwd++;
        int back=0;while(back<BINS&&grey[BINS-1-back])back++;
        int run=Math.max(fwd,back);
        if(run<count*.6)return -1;               // 灰色散在各處，不像倒數扇形
        return run/(double)BINS;
    }

    /** 讀一次記分板（1100 × 500 像素）。回傳這次量到幾列。 */
    int board(int[] p,int w,long now){
        if(flashRef==null)return 0;
        int seen=0;
        for(int i=0;i<5;i++){
            int y=Y0+ROW*i,slot=-1;double best=.75;
            for(int s=0;s<2;s++)for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++){
                double c=Jungle.corr(Jungle.patch(p,w,X+dx,y+s*SLOT+dy,1),flashRef);
                if(c>best){best=c;slot=s;}
            }
            if(slot>=0)slotOf[i]=slot;
            else if(slotOf[i]>=0)slot=slotOf[i];   // 冷卻中反灰對不上樣本：用這局之前認到的格子
            else{
                // 第一次看到就在冷卻：用灰階形狀再比一次
                for(int s=0;s<2;s++){double c=Jungle.corr(gray(Jungle.patch(p,w,X,y+s*SLOT,1)),gray(flashRef));if(c>.80&&c>best){best=c;slot=s;}}
            }
            if(slot<0)continue;
            double f=sweep(p,w,X,y+slot*SLOT,R);
            if(f<0)continue;
            seen++;
            if(f<.03){readyAt[i]=0;said[i]=true;lastF[i]=-1;pendingCycle[i]=0;}
            else{
                // A true new cooldown raises the grey sector sharply. A single spike can be a bad screenshot.
                // Do not modify the previously trusted countdown until a second measurement confirms it.
                if(lastF[i]>=0 && f>lastF[i]+.20){
                    if(++pendingCycle[i]<2)continue;
                    measured[i]=0;readyAt[i]=-1;said[i]=false;lastF[i]=-1;pendingCycle[i]=0;
                }else pendingCycle[i]=0;
                // 轉速：同一次冷卻中前後兩次的比例變化（比例要變小、間隔至少 5 秒）
                if(lastF[i]>f+.03&&now-lastAt[i]>=5000){
                    double t=(now-lastAt[i])/1000.0/(lastF[i]-f);
                    if(t>=60&&t<=200)measured[i]=t;
                }
                lastF[i]=f;lastAt[i]=now;
                long at=now+Math.round(f*total(i)*1000);if(readyAt[i]<=0||Math.abs(at-readyAt[i])>3000)said[i]=false;readyAt[i]=at;}
        }
        return seen;
    }

    static int[] gray(int[] rgb){
        int[] g=new int[rgb.length/3];
        for(int i=0;i<g.length;i++)g[i]=(rgb[i*3]*30+rgb[i*3+1]*59+rgb[i*3+2]*11)/100;
        return g;
    }

    /** 剩餘秒數（-1 = 沒在計，0 = 好了）。 */
    int left(int row,long now){
        long at=readyAt[row];if(at<0)return -1;if(at==0)return 0;
        long ms=at-now;return ms<=0?0:(int)((ms+999)/1000);
    }

    /** 剛轉好的那一列（只回傳一次），沒有回傳 -1。 */
    int justReady(long now){
        for(int i=0;i<5;i++)if(readyAt[i]>0&&!said[i]&&now>=readyAt[i]){said[i]=true;readyAt[i]=0;return i;}
        return -1;
    }

    String name(int row){String n=names[row];return n==null||n.isEmpty()||n.equals("待確認")?"第 "+(row+1)+" 列":n;}

    /** 浮窗一行：「對面閃現：阿璃 85 秒、劫 40 秒」。都好了或沒在計回傳空字串。 */
    String line(long now){
        StringBuilder s=new StringBuilder();
        boolean est=false;
        for(int i=0;i<5;i++){int l=left(i,now);if(l>0){s.append(s.length()==0?"":"、").append(name(i)).append(" ").append(l).append(" 秒");if(measured[i]<=0)est=true;}}
        return s.length()==0?"":"對面閃現"+(est?"（約）":"")+"："+s;
    }
}
