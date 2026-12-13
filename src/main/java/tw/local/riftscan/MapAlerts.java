package tw.local.riftscan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Enemy portrait outlines on the standard iQOO mini-map, normalized to 278 x 282. */
final class MapAlerts {
    static final int W=278,H=282,ANGLES=24;
    private static final int MIN_RING_HITS=19;
    private static final int[][] RINGS=new int[5][ANGLES];
    static {
        for(int i=0;i<5;i++)for(int a=0;a<ANGLES;a++){
            double t=a*Math.PI*2/ANGLES;
            RINGS[i][a]=(int)Math.round((11+i)*Math.sin(t))*W+(int)Math.round((11+i)*Math.cos(t));
        }
    }
    static final class Mark {
        final int x,y,score;
        Mark(int x,int y,int score){this.x=x;this.y=y;this.score=score;}
        int distance(Mark p){int dx=x-p.x,dy=y-p.y;return dx*dx+dy*dy;}
    }
    private final boolean[] outline=new boolean[W*H];
    private List<Mark> previous=new ArrayList<>();
    private List<Mark> previousAllies=new ArrayList<>();
    private final boolean[] active=new boolean[9];
    private final long[] lastSeen=new long[9];
    private long previousAt=-10000,expires;
    private String alert="";
    List<Mark> detect(int[] pixels){return detect(pixels,false);}
    List<Mark> detect(int[] pixels,boolean ally){
        int outlinePixels=0;
        for(int i=0;i<outline.length;i++){
            int c=pixels[i],r=(c>>16)&255,g=(c>>8)&255,b=c&255;
            outline[i]=ally ? b>=65 && b-r>=27 && g-r>=13 && b>=g+4
                           : r>=48 && 100*r>135*g+800 && 100*r>122*b+800;
            if(outline[i])outlinePixels++;
        }
        if(outlinePixels<MIN_RING_HITS)return List.of();
        List<Mark> candidates=new ArrayList<>();
        for(int y=15;y<H-15;y+=2)for(int x=15;x<W-15;x+=2){
            int center=y*W+x,best=0;
            for(int[] ring:RINGS){
                int hits=0,gaps=0;
                for(int a=0;a<ANGLES;a+=3)if(!outline[center+ring[a]])gaps++;
                if(gaps>2)continue;
                for(int d:ring)if(outline[center+d])hits++;
                best=Math.max(best,hits);
            }
            if(best>=MIN_RING_HITS){
                int inside=0;
                for(int dy=-6;dy<=6;dy+=3)for(int dx=-6;dx<=6;dx+=3)if(outline[center+dy*W+dx])inside++;
                if(inside<=18)candidates.add(new Mark(x,y,best));
            }
        }
        candidates.sort(Comparator.comparingInt((Mark m)->m.score).reversed());
        List<Mark> marks=new ArrayList<>();
        for(Mark m:candidates){
            boolean repeated=false;
            for(Mark other:marks)if(other.distance(m)<19*19){repeated=true;break;}
            if(!repeated)marks.add(m);
        }
        return marks;
    }
    // Names describe the lanes as displayed on this minimap, including mirrored matches.
    static final String[] ZONES={"上路","中路","下路","上半河道","下半河道","上半野區","下半野區","左下基地","右上基地"};
    static int zone(Mark m){
        double x=m.x/(double)W,y=m.y/(double)H;
        if(x+1-y<.235)return 7;
        if(1-x+y<.235)return 8;
        if(Math.abs(x+y-1)<.115)return 1;
        if((Math.min(x,y)<.133 || Math.hypot(x,y)<.26) && x+y<1)return 0;
        if((Math.min(1-x,1-y)<.133 || Math.hypot(1-x,1-y)<.26) && x+y>1)return 2;
        if(Math.abs(x-y)<.12 && x>.14 && x<.86)return x+y<1?3:4;
        return x+y<1?5:6;
    }
    private List<Mark> older=new ArrayList<>();
    private long olderAt;
    static Mark uniqueNeighbor(Mark mark,List<Mark> options){
        Mark best=null;double first=Double.POSITIVE_INFINITY,second=first;
        for(Mark other:options){
            double d=Math.sqrt(mark.distance(other));
            if(d<first){second=first;first=d;best=other;}else second=Math.min(second,d);
        }
        return first<=35 && second-first>=8 ? best:null;
    }
    private static Mark origin(Mark end,List<Mark> current,List<Mark> middle,List<Mark> start){
        Mark mid=uniqueNeighbor(end,middle);
        if(mid==null||uniqueNeighbor(mid,current)!=end)return null;
        Mark old=uniqueNeighbor(mid,start);
        return old!=null && uniqueNeighbor(old,middle)==mid?old:null;
    }
    static String convergence(List<Mark> current,List<Mark> middle,List<Mark> start){
        for(int i=0;i<current.size();i++)for(int j=i+1;j<current.size();j++){
            Mark a=current.get(i),b=current.get(j);
            double gap=Math.sqrt(a.distance(b));
            if(gap>58 || gap<19)continue;
            Mark fromA=origin(a,current,middle,start),fromB=origin(b,current,middle,start);
            if(fromA==null||fromB==null||fromA==fromB)continue;
            Mark midA=uniqueNeighbor(a,middle),midB=uniqueNeighbor(b,middle);
            double oldGap=Math.sqrt(fromA.distance(fromB)),midGap=Math.sqrt(midA.distance(midB));
            Mark center=new Mark((a.x+b.x)/2,(a.y+b.y)/2,0);
            if(oldGap-midGap>=4 && midGap-gap>=4 && oldGap-gap>=16 &&
                Math.sqrt(fromA.distance(center))-Math.sqrt(a.distance(center))>=5 &&
                Math.sqrt(fromB.distance(center))-Math.sqrt(b.distance(center))>=5)
                return ZONES[zone(center)]+"附近兩個敵方紅點正靠攏｜先守入口，別單獨迎上。";
        }
        return "";
    }
    private static List<Mark> confirmed(List<Mark> current,List<Mark> previous){
        // Identical pixels reuse the same detected markers across consecutive frames.
        if(current==previous)return current;
        if(current.isEmpty()||previous.isEmpty())return List.of();
        List<Mark> result=new ArrayList<>(),available=new ArrayList<>(previous);
        for(Mark m:current){
            Mark nearest=null;int limit=36*36;
            for(Mark p:available){int distance=p.distance(m);if(distance<=limit){nearest=p;limit=distance;}}
            if(nearest!=null){result.add(m);available.remove(nearest);}
        }
        return result;
    }
    static String positionAdvice(List<Mark> foes,List<Mark> allies){
        // Only compare visible portraits inside the same local area.
        int best=0;String advice="";
        for(Mark anchor:foes){
            int enemies=0,support=0,x=0,y=0;
            for(Mark foe:foes)if(anchor.distance(foe)<=55*55){
                x+=foe.x;y+=foe.y;enemies++;
            }
            Mark center=new Mark(x/enemies,y/enemies,0);
            for(Mark ally:allies)if(center.distance(ally)<=64*64)support++;
            if(enemies<2 && support<1)continue;
            int priority=enemies>=2?100+10*enemies-Math.min(support,5):1;
            if(priority<=best)continue;
            best=priority;
            String evidence=ZONES[zone(center)]+"可見敵 "+enemies+"、友 "+support;
            if(enemies>=2 && support==0)advice=evidence+"｜先別單獨進草，等隊友靠近。";
            else if(enemies>support)advice=evidence+"｜附近敵方較多，先往隊友方向退。";
            else if(enemies>=2)advice=evidence+"｜雙方靠近，先守入口，留控制保後排。";
            else advice=evidence+"｜敵我接近，先看增援再追。";
        }
        return advice;
    }
    private final long[] riverEntry={-10000,-10000};
    private final Mark[] entryMark=new Mark[2];
    private final boolean[] laneGone=new boolean[3];
    private final boolean[] laneTracked=new boolean[3];

    String liveEvents(List<Mark> marks,List<Mark> foes,long now,String upper,String lower){
        String message="";
        for(Mark m:foes){
            int river=zone(m)-3;
            if(river<0||river>1)continue;
            Mark mid=uniqueNeighbor(m,previous);
            if(mid==null||uniqueNeighbor(mid,marks)!=m||zone(mid)==zone(m))continue;
            Mark old=uniqueNeighbor(mid,older);
            if(old==null||uniqueNeighbor(old,previous)!=mid||zone(old)==zone(m)||old.distance(m)<10*10)continue;
            boolean second=now-riverEntry[river]<=4000&&entryMark[river]!=null&&entryMark[river].distance(m)>20*20;
            String objective=river==0?upper:lower;
            if(!objective.isEmpty())message=objective+"｜"+(second?"多個敵方紅點":"敵方紅點")+"轉進"+ZONES[zone(m)]+"，先和隊友會合再探入口。";
            riverEntry[river]=now;entryMark[river]=m;
        }
        for(int lane=0;lane<3;lane++){
            boolean visible=false,confirmedLane=false,departed=false;
            for(Mark m:marks)if(zone(m)==lane)visible=true;
            for(Mark m:foes)if(zone(m)==lane)confirmedLane=true;
            for(Mark m:marks){
                Mark prior=uniqueNeighbor(m,previous);
                if(prior!=null&&zone(prior)==lane&&zone(m)!=lane)departed=true;
            }
            if(confirmedLane){laneTracked[lane]=true;laneGone[lane]=false;lastSeen[lane]=now;}
            if(departed&&!visible)laneTracked[lane]=false;
            long age=now-lastSeen[lane];
            if(!visible && laneTracked[lane] && !laneGone[lane] && age>=5000 && age<9000 && message.isEmpty()){
                message=ZONES[lane]+"紅點已 "+age/1000+" 秒未見｜過河前先確認視野。";
                laneGone[lane]=true;
            }
        }
        return message;
    }
    List<Mark> localFriends=java.util.Collections.emptyList(),localFoes=java.util.Collections.emptyList(); final DragonPlan plan=new DragonPlan(); int pitSide,pitLeft; boolean estimated; Jungle jungle; int[] cache; List<Mark> cacheRed,cacheBlue; int voiceZone=-1; private String eventText="";
    private long eventUntil;
    boolean reusedDetections;
    final Surprise surprise=new Surprise(); boolean urgent; void reset(){surprise.clear();urgent=false;plan.reset();
        java.util.Arrays.fill(laneTracked,false);java.util.Arrays.fill(laneGone,false);java.util.Arrays.fill(entryMark,null);eventUntil=0;
        // Keep the pixel buffer allocated, but invalidate the detections.
        cacheRed=null;cacheBlue=null;reusedDetections=false;
        localFriends=List.of();localFoes=List.of();voiceZone=-1;
        older=List.of();olderAt=0;previousAllies=List.of();previous=List.of();previousAt=-10000;expires=0;alert="";
        java.util.Arrays.fill(active,false);java.util.Arrays.fill(lastSeen,0);
    }
    String update(int[] pixels,long now){return update(pixels,now,"");}
    String update(int[] pixels,long now,String objective){return update(pixels,now,objective,objective);}
    String update(int[] pixels,long now,String upper,String lower){
        voiceZone=-1; if(now-previousAt>3500)reset();
        boolean same=cacheRed!=null&&java.util.Arrays.equals(cache,pixels);
        reusedDetections=same;
        List<Mark> marks=same?cacheRed:detect(pixels);
        List<Mark> allies=same?cacheBlue:detect(pixels,true);if(!same){if(cache==null||cache.length!=pixels.length)cache=new int[pixels.length];System.arraycopy(pixels,0,cache,0,pixels.length);cacheRed=marks;cacheBlue=allies;}
        urgent=surprise.scan(marks,pixels,now); List<Mark> foes=confirmed(marks,previous),friends=confirmed(allies,previousAllies);
        localFriends=friends;localFoes=foes;previousAllies=allies; if(jungle!=null){jungle.track(pixels,foes,now);jungle.field.position(friends,foes);jungle.field.wave(pixels,now);}
        plan.assess(pitSide,pitLeft,estimated,friends,foes,jungle!=null && jungle.nearPit); String event=liveEvents(marks,foes,now,upper,lower);
        if(!event.isEmpty()){eventText=event;eventUntil=now+3200;}
        String movement=now-olderAt<=4500?convergence(marks,previous,older):"";
        String advice=movement.isEmpty()?positionAdvice(foes,friends):movement;
        int[] counts=new int[9];
        for(Mark m:foes)counts[zone(m)]++;
        List<String> newZones=new ArrayList<>();
        for(int i=0;i<9;i++){
            if(counts[i]>0){
                if(!active[i] && (voiceZone<0 || i==3 || i==4))voiceZone=i; if(!active[i])newZones.add(ZONES[i]+(counts[i]>1?" ×"+counts[i]:""));
                active[i]=true;lastSeen[i]=now;
            }else if(now-lastSeen[i]>4500)active[i]=false;
        }
        if(!newZones.isEmpty()){
            alert="小地圖紅點｜"+String.join("、",newZones);expires=now+3200;
        }
        older=previous;olderAt=previousAt;previous=marks;previousAt=now;
        if(now<eventUntil)return eventText;
        if(now<expires&&!advice.isEmpty())return alert+"\n"+advice;
        if(!advice.isEmpty())return advice;
        return now<expires?alert:"";
    }
}






