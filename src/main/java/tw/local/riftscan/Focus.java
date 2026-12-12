package tw.local.riftscan;

import java.util.ArrayList;
import java.util.List;

/**
 * 聚焦模式：只判斷「我的英雄」會不會被突襲。
 * 座標都在 278 x 282 的小地圖上；不依賴 Android 類別，方便單元測試。
 */
final class Focus {
    static final int NEAR=85,CLOSE=55,BASE_SKIP=7;
    /** 提早預警：120 px 內正朝我走的敵人就先報；小地圖上英雄走路約 6.5 px/秒（估算到達秒數用）。 */
    static final int FAR=120,FIGHT_R=28,FIGHT_MAX=200;static final double WALK=6.5,MAX_SPEED=16;
    /** 種類：0 接近、1 消失、2 打野、3 人數、4 隊友開戰。 */
    static final int APPROACH=0,VANISH=1,JUNGLER=2,COUNT=3,FIGHT=4,TIMING=5;
    static final String[] DIRS={"右","右下","下","左下","左","左上","上","右上"};

    static final class Threat {
        final int level,kind;final String text,voice;boolean speak,enemyCountConfirmed;
        final boolean approachMotionConfirmed;
        Threat(int level,int kind,String text,String voice){this(level,kind,text,voice,false);}
        Threat(int level,int kind,String text,String voice,boolean approachMotionConfirmed){
            this.level=level;this.kind=kind;this.text=text;this.voice=voice;
            this.approachMotionConfirmed=approachMotionConfirmed;
        }
    }
    static final class Gone {
        final MapAlerts.Mark at;final long since;final boolean toward,jungler;final String name;boolean lane;
        /** 消失前的速度（px/秒），用來推估現在大概走到哪。 */
        double vx,vy;long seen;
        Gone(MapAlerts.Mark at,long since,boolean toward,boolean jungler,String name){this.at=at;this.since=since;this.toward=toward;this.jungler=jungler;this.name=name;}
    }
    /** 依小地圖頭像辨認是記分板敵方第幾列；認不出回傳 -1。 */
    interface Namer { int row(int[] pixels,MapAlerts.Mark m); }

    MapAlerts.Mark me;
    boolean ring;
    long meAt=-100000,prevAt=-100000,olderAt=-100000,lastSpoke=-100000;
    List<MapAlerts.Mark> prevBlue=new ArrayList<>(),olderBlue=new ArrayList<>();
    final long[] fightQuiet=new long[MapAlerts.ZONES.length];
    Threat lastFight;long fightUntil;
    /** 我方基地（小地圖左下）。 */
    static final MapAlerts.Mark HOME=new MapAlerts.Mark(26,256,0);
    /** 建議撤退方向（單位向量，0 表示沒有）與說法，例如「左下塔下」。 */
    double rx,ry;String go="",goDir="";
    /** 浮窗小地圖用：這一張的敵我位置、消失敵人的推估位置、開戰地點。 */
    List<MapAlerts.Mark> seenRed=new ArrayList<>(),seenBlue=new ArrayList<>(),ghosts=new ArrayList<>();
    MapAlerts.Mark fightAt;
    /** 疑似陣亡：綠框消失 5 秒以上，再出現時已在基地。deathAt 為消失時間，deathZone 為消失前所在區域。 */
    long fieldAt=-1,lostAt=-1,deathAt=-1;int fieldZone=-1,deathZone=-1;
    /** 最後一次看到自己時，身邊的敵人狀況（陣亡復盤用）。 */
    String around="",deathNote="";
    int enemiesNear,alliesNear;
    List<MapAlerts.Mark> prev=new ArrayList<>(),older=new ArrayList<>();
    /** prev 每個紅點在我附近連續待了多久（起始時間），用來認出一直跟我對線的人。 */
    List<Long> prevSince=new ArrayList<>(),since=new ArrayList<>();
    /** 2026-12-07 實機監控：中路對線對手一直在旁邊，會每 20～40 秒誤報「接近」。待 8 秒以上就當成對線中。 */
    static final long LANE_MS=8000;static final int DIVE=40;
    final List<Gone> gone=new ArrayList<>();
    final long[] quiet=new long[5];
    final int[] laneHits=new int[5];
    String[] enemyNames=new String[5];
    Threat threat;

    void reset(){
        me=null;ring=false;meAt=prevAt=olderAt=lastSpoke=-100000;prev=new ArrayList<>();older=new ArrayList<>();prevSince=new ArrayList<>();prevBlue=new ArrayList<>();olderBlue=new ArrayList<>();java.util.Arrays.fill(fightQuiet,0);lastFight=null;fightAt=null;rx=ry=0;go=goDir="";ghosts=new ArrayList<>();seenRed=new ArrayList<>();seenBlue=new ArrayList<>();
        gone.clear();threat=null;java.util.Arrays.fill(quiet,0);
    }
    void newMatch(){reset();fieldAt=lostAt=deathAt=-1;fieldZone=deathZone=-1;java.util.Arrays.fill(laneHits,0);enemyNames=new String[5];}

    static double dist(MapAlerts.Mark a,MapAlerts.Mark b){return Math.sqrt(a.distance(b));}
    static String dir(MapAlerts.Mark me,MapAlerts.Mark m){
        double a=Math.atan2(m.y-me.y,m.x-me.x);
        int i=(int)Math.round(a/(Math.PI/4));
        return DIRS[(i+8)%8];
    }

    // 2026-12-07 實機截圖量測：自己綠框半徑 11～14、敵方紅框 11～14，紅箭頭在框外 17～23。
    static final int[][][] RING=new int[16][6][2];
    static{for(int i=0;i<16;i++)for(int r=10;r<=15;r++){RING[i][r-10][0]=(int)Math.round(r*Math.cos(i*Math.PI/8));RING[i][r-10][1]=(int)Math.round(r*Math.sin(i*Math.PI/8));}}

    /** 自己的頭像外圈是綠色框；找最完整的綠圈中心。 */
    static MapAlerts.Mark selfRing(int[] p){
        int W=MapAlerts.W,H=MapAlerts.H,best=0,bx=-1,by=-1;
        // 2026-12-08 實機：泉水、上路沿地圖左緣時綠框中心離邊只有 7～12 px，所以邊緣也要找（框外的點跳過）
        for(int y=4;y<H-4;y+=2)for(int x=4;x<W-4;x+=2){
            int hits=0;
            for(int k=0;k<16;k++){
                if(hits+16-k<10)break;
                for(int r=10;r<=15;r++){
                    int[] o=RING[k][r-10];
                    int px=x+o[0],py=y+o[1];if(px<0||py<0||px>=W||py>=H)continue;
                    int c=p[py*W+px],g=(c>>8)&255;
                    if(g>100&&g>(c&255)*1.5&&g>((c>>16)&255)*1.22){hits++;break;}
                }
            }
            if(hits>best){best=hits;bx=x;by=y;}
        }
        return best>=10?new MapAlerts.Mark(bx,by,best):null;
    }

    static boolean white(int c){
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
        return r>=200&&g>=200&&b>=200&&Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<=40;
    }
    /** 備用：鏡頭白框的中心（沒拖動視角時就是自己的位置）。 */
    static MapAlerts.Mark camera(int[] p){
        int W=MapAlerts.W,H=MapAlerts.H;
        int[] rows=new int[H],cols=new int[W];
        for(int y=0;y<H;y++)for(int x=0;x<W;x++)if(white(p[y*W+x])){rows[y]++;cols[x]++;}
        int top=-1,bottom=-1,left=-1,right=-1;
        for(int y=0;y<H;y++)if(rows[y]>=30){if(top<0)top=y;bottom=y;}
        for(int x=0;x<W;x++)if(cols[x]>=20){if(left<0)left=x;right=x;}
        if(top<0||left<0)return null;
        int w=right-left,h=bottom-top;
        if(w<40||w>150||h<30||h>130)return null;
        return new MapAlerts.Mark((left+right)/2,(top+bottom)/2,0);
    }

    static boolean red(int c){
        int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
        return r>=48&&100*r>135*g+800&&100*r>122*b+800;
    }
    /**
     * 敵方頭像紅框外的小紅箭頭＝他面向的方向（弧度，y 向下）；看不出來回傳 NaN。
     * 在半徑 17～23 數紅點，分 12 個 30° 扇區：相鄰兩區要佔七成以上、至少 8 點，總數過多（塔、龍坑等雜訊）就放棄。
     */
    static double heading(int[] p,MapAlerts.Mark m){
        int[] bins=new int[12];int total=0;
        for(int r=17;r<=23;r++)for(int k=0;k<72;k++){
            double t=k*Math.PI/36;
            int x=(int)Math.round(m.x+r*Math.cos(t)),y=(int)Math.round(m.y+r*Math.sin(t));
            if(x<0||y<0||x>=MapAlerts.W||y>=MapAlerts.H||!red(p[y*MapAlerts.W+x]))continue;
            bins[k/6]++;total++;
        }
        if(total>40)return Double.NaN;
        int best=-1,sum=0;
        for(int i=0;i<12;i++){int s=bins[i]+bins[(i+1)%12];if(s>sum){sum=s;best=i;}}
        if(sum<8||sum<.7*total)return Double.NaN;
        double a=bins[best],b=bins[(best+1)%12];
        return ((best+.5)+b/(a+b))*Math.PI/6;
    }
    /** 箭頭指向我（夾角 40° 內）。 */
    static boolean facing(int[] p,MapAlerts.Mark m,MapAlerts.Mark me){
        double h=heading(p,m);if(Double.isNaN(h))return false;
        double d=Math.abs(Math.atan2(me.y-m.y,me.x-m.x)-h)%(2*Math.PI);
        return Math.min(d,2*Math.PI-d)<=Math.toRadians(40);
    }

    MapAlerts.Mark locate(int[] p,long now){
        MapAlerts.Mark found=selfRing(p);ring=found!=null;
        if(found==null)found=camera(p);
        deathAt=-1;
        if(found!=null){
            boolean base=MapAlerts.zone(found)>=BASE_SKIP;
            if(base&&lostAt>0&&now-lostAt>=5000&&fieldZone>=0){deathAt=lostAt;deathZone=fieldZone;deathNote=around;fieldZone=-1;}
            if(!base){fieldAt=now;fieldZone=MapAlerts.zone(found);}else if(deathAt<0&&lostAt<0)fieldZone=-1;
            lostAt=-1;me=found;meAt=now;
        }else{
            if(lostAt<0&&fieldAt>=0&&fieldAt==meAt)lostAt=meAt;
            if(now-meAt>2500)me=null;
        }
        return me;
    }

    /** 撤退方向：遠離威脅、偏向我方基地，有隊友在那個方向時往隊友靠。 */
    void route(List<MapAlerts.Mark> red,List<MapAlerts.Mark> blue,Field jg,long now){
        double ax=0,ay=0;int n=0;
        List<MapAlerts.Mark> foes=new ArrayList<>();
        for(MapAlerts.Mark m:red)if(dist(me,m)<=FAR)foes.add(m);
        for(Gone g:gone){MapAlerts.Mark q=predict(g,now);foes.add(q==null?g.at:q);}
        if(jg!=null&&jg.seen>=0&&now-jg.seen<=15000)foes.add(new MapAlerts.Mark(jg.x,jg.y,0));
        for(MapAlerts.Mark m:foes){double d=Math.max(8,dist(me,m));if(d>FAR+20)continue;ax+=(me.x-m.x)/(d*d);ay+=(me.y-m.y)/(d*d);n++;}
        double hx=HOME.x-me.x,hy=HOME.y-me.y,hd=Math.hypot(hx,hy);
        if(hd>1){hx/=hd;hy/=hd;}else{hx=hy=0;}
        double an=Math.hypot(ax,ay);
        if(n==0||an==0){rx=hx;ry=hy;}
        else{ax/=an;ay/=an;rx=ax+.6*hx;ry=ay+.6*hy;double r=Math.hypot(rx,ry);if(r<.2){rx=-ay;ry=ax;r=1;}rx/=r;ry/=r;}
        MapAlerts.Mark ally=null;double best=1e9;
        for(MapAlerts.Mark b:blue){double d=dist(me,b);if(d<=12||d>110)continue;
            double cos=((b.x-me.x)*rx+(b.y-me.y)*ry)/d;if(cos>.5&&d<best){best=d;ally=b;}}
        goDir=hd<=1&&n==0?"":dir(me,new MapAlerts.Mark((int)Math.round(me.x+rx*40),(int)Math.round(me.y+ry*40),0));
        go=goDir.isEmpty()?"":goDir+(ally!=null?"隊友那邊":rx*hx+ry*hy>.7?"塔下":"");
    }
    String retreat(){return go.isEmpty()?"先退":"往"+go+"退";}
    String retreatVoice(){return goDir.isEmpty()?"先退":"往"+goDir+"退";}

    private String label(Namer namer,int[] p,MapAlerts.Mark m){
        if(namer==null)return "";
        int row=namer.row(p,m);
        return row>=0&&row<5&&enemyNames[row]!=null&&!enemyNames[row].equals("待確認")?enemyNames[row]:"";
    }

    private Threat pick(Threat best,Threat t){
        if(best==null||t.level>best.level)return t;
        if(t.level==best.level&&best.kind==COUNT&&t.approachMotionConfirmed)return t;
        return best;
    }

    /**
     * @param red   這一張的敵方紅點
     * @param blue  這一張的友方藍點
     * @param jg    打野追蹤（可為 null）
     * @param low   自己低血量
     * @param game  遊戲時間（秒，不明為 -1），用來記錄對線對手
     */
    Threat update(List<MapAlerts.Mark> red,List<MapAlerts.Mark> blue,int[] p,long now,Field jg,boolean low,Namer namer,int game){
        if(now-prevAt>3500){prev=new ArrayList<>();older=new ArrayList<>();prevSince=new ArrayList<>();prevBlue=new ArrayList<>();olderBlue=new ArrayList<>();gone.clear();}
        locate(p,now);
        threat=null;enemiesNear=alliesNear=0;
        if(me==null||MapAlerts.zone(me)>=BASE_SKIP){
            gone.clear();
            since=new ArrayList<>();
            shift(red,blue,p,now);
            return null;
        }
        for(MapAlerts.Mark m:red)if(dist(me,m)<=NEAR)enemiesNear++;
        since=new ArrayList<>();
        for(MapAlerts.Mark m:red){
            long t=now;
            if(dist(me,m)<=NEAR+20){
                MapAlerts.Mark p1=MapAlerts.uniqueNeighbor(m,prev);int i=p1==null?-1:prev.indexOf(p1);
                if(i>=0&&i<prevSince.size()&&MapAlerts.uniqueNeighbor(p1,red)==m)t=prevSince.get(i);
            }
            since.add(t);
        }
        for(MapAlerts.Mark m:blue){double d=dist(me,m);if(d<=NEAR&&d>12)alliesNear++;}
        Threat best=null;
        seenRed=new ArrayList<>(red);seenBlue=new ArrayList<>(blue);
        {MapAlerts.Mark n=null;int k=0;for(MapAlerts.Mark m:red)if(dist(me,m)<=FAR){k++;if(n==null||dist(me,m)<dist(me,n))n=m;}
         if(ring)around=n==null?"身邊 "+FAR+" px 內沒看到敵人":"最近的敵人在"+dir(me,n)+"方 "+(int)dist(me,n)+" px（共 "+k+" 名）";}
        route(red,blue,jg,now);

        // 規則 D：人數
        if(enemiesNear>=2&&alliesNear==0)best=pick(best,new Threat(3,COUNT,"附近敵 "+enemiesNear+"、友 0｜"+retreat(),"附近敵人多，"+retreatVoice()));
        else if(enemiesNear>alliesNear+1)best=pick(best,new Threat(2,COUNT,"附近敵 "+enemiesNear+"、友 "+alliesNear+"｜敵多，"+retreat(),"敵人比較多，"+retreatVoice()));

        // 規則 A：逼近（敵人自己在移動，連續兩張都更靠近我）；120 px 內就提早報，並估算幾秒會到
        MapAlerts.Mark closest=null;double closestEta=1e9;int coming=0;
        for(MapAlerts.Mark m:red){
            double d=dist(me,m);if(d>FAR||lingering(red,m,now)&&d>DIVE)continue;
            MapAlerts.Mark p1=MapAlerts.uniqueNeighbor(m,prev);
            if(p1==null||MapAlerts.uniqueNeighbor(p1,red)!=m||dist(m,p1)<3)continue;
            double step=dist(me,p1)-d;if(step<4)continue;
            MapAlerts.Mark o=MapAlerts.uniqueNeighbor(p1,older);
            if(o==null||MapAlerts.uniqueNeighbor(o,prev)!=p1||dist(me,o)-dist(me,p1)<2)continue;
            double secs=Math.max(0.3,(now-olderAt)/1000.0),v=Math.min(MAX_SPEED,(dist(me,o)-d)/secs);
            double eta=Math.max(0,d-20)/Math.max(1,v);
            coming++;
            if(eta<closestEta){closest=m;closestEta=eta;}
        }
        // 箭頭朝我：只要一張畫面；有前一張時還要確定真的有靠近
        if(closest==null)for(MapAlerts.Mark m:red){
            double d=dist(me,m);if(d>NEAR||d<16||lingering(red,m,now)&&d>DIVE||!facing(p,m,me))continue;
            MapAlerts.Mark p1=MapAlerts.uniqueNeighbor(m,prev);
            if(p1!=null&&dist(me,p1)-d<3)continue;
            double eta=Math.max(0,d-20)/WALK;
            if(eta<closestEta){closest=m;closestEta=eta;}
        }
        if(closest!=null){
            String who=label(namer,p,closest),side=dir(me,closest);
            double d=dist(me,closest);int eta=(int)Math.round(closestEta);
            boolean near=d<=CLOSE||eta<=3;
            int level=near?3:d<=NEAR||eta<=8?2:1;
            String soon=near?"｜很近，"+retreat():"｜約 "+Math.max(1,eta)+" 秒到，"+retreat();
            best=pick(best,new Threat(level,APPROACH,side+"方"+(who.isEmpty()?"敵人":who)+"正過來"+soon,
                side+(who.isEmpty()?"有人來":who+"來了")+"，"+retreatVoice(),coming>0));
        }
        if(coming>=2&&(best==null||best.level<3||best.kind==COUNT))best=(new Threat(3,APPROACH,coming+" 名敵人正往你這邊｜"+retreat(),"多名敵人過來，"+retreatVoice(),true));

        // 規則 B：附近的敵人消失（進霧或草）
        int[] last=prevPixels;
        for(MapAlerts.Mark p1:prev){
            double d=dist(me,p1);if(d>FAR||d<22)continue;
            boolean still=false;for(MapAlerts.Mark m:red)if(dist(m,p1)<30){still=true;break;}
            if(still)continue;
            boolean dup=false;for(Gone g:gone)if(dist(g.at,p1)<20){dup=true;break;}
            if(dup)continue;
            MapAlerts.Mark o=MapAlerts.uniqueNeighbor(p1,older);
            if(o!=null&&MapAlerts.uniqueNeighbor(o,prev)!=p1)o=null;
            boolean toward=(o!=null&&dist(me,o)-d>=3)||(last!=null&&facing(last,p1,me));
            if(d>NEAR+20&&!toward)continue;   // 遠的只管朝我走的
            boolean jungler=jg!=null&&jg.seen>=0&&prevAt-jg.seen<=2500&&Math.hypot(jg.x-p1.x,jg.y-p1.y)<25;
            int i=prev.indexOf(p1);boolean lane=i>=0&&i<prevSince.size()&&prevAt-prevSince.get(i)>=LANE_MS;
            if(lane&&!toward&&!jungler)continue;   // 對線對手退回霧裡，不提醒
            Gone g=new Gone(p1,now,toward,jungler,last==null?"":label(namer,last,p1));g.lane=lane;g.seen=prevAt;
            if(o!=null&&prevAt>olderAt){double secs=(prevAt-olderAt)/1000.0;g.vx=(p1.x-o.x)/secs;g.vy=(p1.y-o.y)/secs;
                double sp=Math.hypot(g.vx,g.vy);if(sp>MAX_SPEED){g.vx*=MAX_SPEED/sp;g.vy*=MAX_SPEED/sp;}}
            gone.add(g);
        }
        for(int i=gone.size()-1;i>=0;i--){
            Gone g=gone.get(i);boolean back=false;
            for(MapAlerts.Mark m:red)if(dist(m,g.at)<35){back=true;break;}
            if(back||now-g.since>8000)gone.remove(i);
        }
        ghosts=new ArrayList<>();
        for(Gone g:gone){MapAlerts.Mark q=predict(g,now);ghosts.add(q==null?g.at:q);}
        for(Gone g:gone){
            int level=Math.min(3,(g.toward&&!g.lane?2:1)+(g.jungler?1:0));
            String who=g.jungler?"打野":g.name.isEmpty()?"敵人":g.name;
            String guess="";
            MapAlerts.Mark at=predict(g,now);
            if(g.toward&&at!=null){
                double d=dist(me,at);
                if(d<=30){guess="，可能已在你身邊草叢";level=3;}
                else{double sp=Math.hypot(g.vx,g.vy);int eta=(int)Math.round((d-20)/Math.max(WALK,sp));
                    guess="，推估約 "+Math.max(1,eta)+" 秒到";if(eta<=4)level=Math.max(level,3);}
            }else if(g.toward)guess="，正往你這邊";
            if(g.toward||level>=2)guess+="｜"+retreat();
            best=pick(best,new Threat(level,VANISH,who+"在你"+dir(me,g.at)+"方消失 "+Math.max(1,(now-g.since)/1000)+" 秒"+guess,
                (g.jungler?"打野":"敵人")+"在"+dir(me,g.at)+"消失"+(g.toward?"，"+retreatVoice():"")));
        }

        // 規則 C：打野動向
        if(jg!=null&&jg.seen>=0&&jg.last>=0){
            long age=now-jg.seen;
            if(age>=2000&&age<=15000){
                MapAlerts.Mark j=new MapAlerts.Mark(jg.x,jg.y,0);
                if(dist(me,j)<=120){
                    boolean toward=jg.dx*jg.dx+jg.dy*jg.dy>=16&&jg.dx*(me.x-jg.x)+jg.dy*(me.y-jg.y)>0;
                    best=pick(best,new Threat(toward?2:1,JUNGLER,"打野 "+age/1000+" 秒前在"+MapAlerts.ZONES[jg.last]+(toward?"，正往你這邊｜"+retreat():"，離你不遠"),toward?"打野往你這邊，"+retreatVoice():"打野在附近"));
                }
            }
        }

        if(best!=null&&low&&best.level<3&&best.kind!=FIGHT)best=new Threat(best.level+1,best.kind,"低血量｜"+best.text,best.voice,best.approachMotionConfirmed);

        // 規則 E：隊友在別處開戰（自己身邊沒事時才報）
        if(lastFight==null||now>=fightUntil)fightAt=null;
        Threat fight=fight(red,blue,now);
        if(fight!=null){lastFight=fight;fightUntil=now+8000;}
        else if(lastFight!=null&&now<fightUntil)fight=new Threat(lastFight.level,FIGHT,lastFight.text,lastFight.voice);
        if(fight!=null&&(best==null||best.level<2))best=fight;

        if(best!=null&&best.kind==COUNT){
            int confirmedNear=0;
            for(MapAlerts.Mark mark:red){
                if(dist(me,mark)>NEAR)continue;
                MapAlerts.Mark prior=MapAlerts.uniqueNeighbor(mark,prev);
                if(prior!=null&&MapAlerts.uniqueNeighbor(prior,red)==mark)confirmedNear++;
            }
            best.enemyCountConfirmed=confirmedNear==enemiesNear;
        }

        // 語音：等級 3 每類 6 秒一次；等級 2 每類 10 秒一次；任兩句至少隔 2.5 秒
        if(best!=null&&now-lastSpoke>=2500){
            // 人數劣勢先顯示文字，紅點都確認後才播放語音。
            boolean say=best.level>=2&&(best.kind!=COUNT||best.enemyCountConfirmed);
            if(say&&now>=quiet[best.kind]){best.speak=true;quiet[best.kind]=now+(best.level>=3?6000:10000);lastSpoke=now;}
        }

        // 對線對手：開局 1～4 分鐘，誰最常跟我在同一路
        if(namer!=null&&game>=60&&game<=240){
            int myZone=MapAlerts.zone(me);
            if(myZone<=2)for(MapAlerts.Mark m:red)if(MapAlerts.zone(m)==myZone){int row=namer.row(p,m);if(row>=0&&row<5)laneHits[row]++;}
        }
        threat=best;shift(red,blue,p,now);
        return best;
    }
    int[] prevPixels;

    /** 消失的敵人照消失前的速度往前推（最多推 6 秒）。速度不明時回傳 null。 */
    static MapAlerts.Mark predict(Gone g,long now){
        if(g.vx==0&&g.vy==0)return null;
        double t=Math.min(6,(now-g.seen)/1000.0);
        int x=(int)Math.round(g.at.x+g.vx*t),y=(int)Math.round(g.at.y+g.vy*t);
        return new MapAlerts.Mark(Math.max(0,Math.min(MapAlerts.W-1,x)),Math.max(0,Math.min(MapAlerts.H-1,y)),0);
    }

    static int countNear(List<MapAlerts.Mark> ms,double cx,double cy,double r,MapAlerts.Mark skip){
        int n=0;for(MapAlerts.Mark m:ms){if(skip!=null&&dist(m,skip)<=12)continue;if(Math.hypot(m.x-cx,m.y-cy)<=r)n++;}return n;
    }

    /** 隊友交戰：同一團（28 px 內）有敵有友、總共 3 人以上，而且剛有人加入或已經 5 人以上。 */
    private Threat fight(List<MapAlerts.Mark> red,List<MapAlerts.Mark> blue,long now){
        double bx=0,by=0;int bf=0,be=0;
        for(MapAlerts.Mark seed:red){
            if(dist(me,seed)<=NEAR)continue;   // 自己身邊由規則 D 處理
            int e=countNear(red,seed.x,seed.y,FIGHT_R,null),f=countNear(blue,seed.x,seed.y,FIGHT_R,me);
            if(e<1||f<1||e+f<3)continue;
            if(e+f>be+bf){bx=seed.x;by=seed.y;be=e;bf=f;}
        }
        if(be+bf<3)return null;
        MapAlerts.Mark c=new MapAlerts.Mark((int)bx,(int)by,0);
        double d=dist(me,c);if(d>FIGHT_MAX)return null;
        int before=countNear(older,bx,by,FIGHT_R+6,null)+countNear(olderBlue,bx,by,FIGHT_R+6,me);
        boolean joined=before<be+bf,big=be+bf>=5;
        if(!joined&&!big)return null;
        int zone=MapAlerts.zone(c);
        if(now<fightQuiet[zone])return null;
        fightQuiet[zone]=now+25000;
        int eta=(int)Math.round(d/WALK);
        String advice=bf>=be?"可以去支援":be>bf+1?"敵多，別單獨進場":"靠過去先看";
        String place=MapAlerts.ZONES[zone],way=dir(me,c);
        int level=be+bf>=4?2:1;
        fightAt=c;
        String move=be>bf+1?"":"往"+way+"走約 "+Math.max(1,eta)+" 秒";
        return new Threat(level,FIGHT,place+"開戰：友 "+bf+"、敵 "+be+"｜"+advice+(move.isEmpty()?"（離你約 "+Math.max(1,eta)+" 秒）":"，"+move),
            place+"開戰，"+(bf>=be?"可以支援，往"+way+"走":be>bf+1?"敵人多，別單獨去":"往"+way+"靠過去看"));
    }
    private boolean lingering(List<MapAlerts.Mark> red,MapAlerts.Mark m,long now){
        int i=red.indexOf(m);return i>=0&&i<since.size()&&now-since.get(i)>=LANE_MS;
    }
    private void shift(List<MapAlerts.Mark> red,List<MapAlerts.Mark> blue,int[] p,long now){
        if(prevPixels==null||prevPixels.length!=p.length)prevPixels=new int[p.length];
        System.arraycopy(p,0,prevPixels,0,p.length);
        older=prev;prev=new ArrayList<>(red);olderAt=prevAt;prevAt=now;olderBlue=prevBlue;prevBlue=new ArrayList<>(blue);
        if(since.size()!=red.size()){since=new ArrayList<>();for(int i=0;i<red.size();i++)since.add(now);}
        prevSince=since;
    }

    /** 最常和我同路的敵方列（至少出現 5 次），否則 -1。 */
    int laneFoe(){
        int best=-1;for(int i=0;i<5;i++)if(laneHits[i]>=5&&(best<0||laneHits[i]>laneHits[best]))best=i;
        return best;
    }

    static final java.util.Set<String> ENGAGE=java.util.Set.of("布里茨","瑟雷西","納帝魯斯","墨菲特","阿璃","亞歷斯塔","派克","趙信","李星","古拉格斯","加里歐","賽恩","阿姆姆","慎");

    /** 依我的定位替敵方 5 人打分，回傳威脅最高的兩個名字（由高到低）。 */
    static List<String> rank(String myRole,String[] foes,String[] foeRoles){
        boolean squishy=myRole.equals("marksman")||myRole.equals("mage")||myRole.equals("support");
        boolean tanky=myRole.equals("tank")||myRole.equals("fighter");
        List<String> names=new ArrayList<>();List<Integer> scores=new ArrayList<>();
        for(int i=0;i<foes.length;i++){
            String n=foes[i],r=foeRoles[i]==null?"":foeRoles[i];
            if(n==null||n.isEmpty()||n.equals("待確認"))continue;
            int s=switch(r){
                case "assassin"->squishy?3:tanky?1:2;
                case "fighter"->2;
                case "mage"->2;
                case "marksman"->tanky?2:1;
                case "tank"->myRole.equals("assassin")?2:1;
                default->1;
            };
            if(ENGAGE.contains(n))s=Math.max(s,myRole.equals("tank")?2:3);
            int at=0;while(at<scores.size()&&scores.get(at)>=s)at++;
            names.add(at,n);scores.add(at,s);
        }
        return names.size()>2?names.subList(0,2):names;
    }
}
