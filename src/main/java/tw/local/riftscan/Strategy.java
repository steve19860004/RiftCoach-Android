package tw.local.riftscan;

import java.util.List;

/**
 * 3.6 明確戰略指令：每次取樣只給「一個」現在該做的事，顯示在浮窗第一行。
 * 撤退 > 回城 > 進攻 > 支援 > 推線 > 保守吃兵 > 正常吃兵。
 * 不依賴 Android 類別，方便單元測試。
 */
final class Strategy {
    static final int NONE=0,FARM=1,SAFE=2,PUSH=3,HELP=4,FIGHT=5,RECALL=6,RETREAT=7;
    static final String[] ICON={"","🌾","🛡","➡","🤝","⚔","🏠","🏃"};
    /** 推線判定：離我 150 px 以上才算「在遠處」。 */
    static final int FAR=150;
    /** 同一指令至少維持 3 秒，避免浮窗每張畫面跳來跳去；更緊急的指令可以直接蓋掉。 */
    static final long HOLD=3000;

    static final class Order {
        final int kind;final String text,voice;
        Order(int kind,String text,String voice){this.kind=kind;this.text=text;this.voice=voice;}
        String line(){return kind==NONE?"":ICON[kind]+" "+text;}
    }

    Order current=new Order(NONE,"","");long since=-100000,spoke=-100000;
    /** 這次指令是否該唸出來（切換到進攻／支援／推線／回城時，20 秒內同類只唸一次）。 */
    boolean speak;

    void reset(){current=new Order(NONE,"","");since=spoke=-100000;speak=false;}

    /**
     * @param f       已經跑過 update() 的聚焦狀態（我的位置、附近敵友、撤退方向）
     * @param t       這一張的突襲提醒（可為 null）
     * @param red     全圖看得到的敵人
     * @param low     自己疑似低血量
     * @param gap     團隊經濟差（未知為 Integer.MIN_VALUE）
     * @param pitLeft 龍坑剩餘秒數（不明為 -1）
     */
    static Order decide(Focus f,Focus.Threat t,List<MapAlerts.Mark> red,boolean low,int gap,int pitLeft){
        MapAlerts.Mark me=f.me;
        if(me==null)return new Order(NONE,"","");
        int zone=MapAlerts.zone(me);
        if(zone==7)return new Order(FARM,"補完裝就回線上","");
        int en=f.enemiesNear,al=f.alliesNear;
        int missing=Math.max(0,5-red.size());
        boolean known=gap!=Integer.MIN_VALUE;

        // 1. 撤退：有等級 2 以上的突襲提醒，或低血量時附近有敵人
        if(t!=null&&t.kind<Focus.FIGHT&&t.level>=2)return new Order(RETREAT,"撤退："+f.retreat(),"");
        if(low&&en>0)return new Order(RETREAT,"撤退：低血量，"+f.retreat(),"");
        // 2. 回城：低血量但身邊沒人
        if(low)return new Order(RECALL,"回城補血，別硬吃這波兵","回城補血");
        // 3. 進攻：身邊人數優勢，而且沒有一堆人沒露面
        if(en>=1&&al>=en+1&&missing<=2)return new Order(FIGHT,"進攻：附近友 "+(al+1)+" 敵 "+en+"，人數優勢","可以打，人數優勢");
        // 4. 支援：隊友在別處開戰而且我方不吃虧
        if(t!=null&&t.kind==Focus.FIGHT&&t.text.contains("可以去支援"))return new Order(HELP,"支援："+t.text.substring(0,t.text.indexOf('｜')),"去支援");
        // 5. 龍快出來、我方不落後：先推線再去集合
        if(pitLeft>0&&pitLeft<=45&&(!known||gap>-2000))return new Order(SAFE,"龍 "+pitLeft+" 秒後，先清線再往龍坑集合","");
        // 6. 很多人沒露面：保守
        if(missing>=3)return new Order(SAFE,"保守吃兵："+missing+" 人沒露面，別過河道","");
        // 7. 敵人大多在遠處：安全推線
        int far=0;for(MapAlerts.Mark m:red)if(Focus.dist(me,m)>FAR)far++;
        if(en==0&&missing<=1&&far>=3&&(!known||gap>-3000))return new Order(PUSH,"推線：敵方 "+far+" 人在遠處，可以推塔","可以推線");
        // 8. 經濟落後
        if(known&&gap<=-2000)return new Order(SAFE,"保守吃兵：經濟落後 "+(-gap)+"，等隊友","");
        // 9. 經濟領先而且資訊清楚
        if(known&&gap>=2000&&missing<=1&&en<=1)return new Order(PUSH,"壓線：經濟領先 "+gap+"，可以找機會","");
        return new Order(FARM,missing>=2?"吃兵："+missing+" 人沒露面，留意草叢":"正常吃兵","");
    }

    /** 加上 3 秒防抖：較緊急（kind 較大）的可直接換，較不緊急的要等目前指令滿 3 秒。 */
    Order update(Focus f,Focus.Threat t,List<MapAlerts.Mark> red,boolean low,int gap,int pitLeft,long now){
        Order next=decide(f,t,red,low,gap,pitLeft);speak=false;
        boolean change=next.kind!=current.kind||!next.text.equals(current.text);
        if(change&&(next.kind>=current.kind||now-since>=HOLD)){
            if(next.kind!=current.kind){since=now;
                if(!next.voice.isEmpty()&&now-spoke>=20000){speak=true;spoke=now;}}
            current=next;
        }
        return current;
    }
}
