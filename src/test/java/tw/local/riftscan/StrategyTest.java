package tw.local.riftscan;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class StrategyTest {
    static MapAlerts.Mark m(int x,int y){return new MapAlerts.Mark(x,y,22);}
    static final int NO=Integer.MIN_VALUE;
    /** 我在下路（右下），附近敵 en、友 al。 */
    static Focus at(int x,int y,int en,int al){Focus f=new Focus();f.me=m(x,y);f.enemiesNear=en;f.alliesNear=al;f.go="左下塔下";f.goDir="左下";return f;}

    @Test public void retreatBeatsEverything(){
        Focus f=at(230,250,2,0);
        Focus.Threat t=new Focus.Threat(3,Focus.COUNT,"附近敵 2、友 0","");
        Strategy.Order o=Strategy.decide(f,t,List.of(m(220,240),m(240,245),m(60,40),m(80,30),m(100,100)),false,NO,-1);
        assertEquals(Strategy.RETREAT,o.kind);assertTrue(o.text.contains("往左下塔下退"));
    }
    @Test public void lowHpAloneRecalls(){
        assertEquals(Strategy.RECALL,Strategy.decide(at(230,250,0,0),null,List.of(m(60,40),m(80,30),m(100,100),m(40,60),m(90,50)),true,NO,-1).kind);
    }
    @Test public void numbersAdvantageAttacks(){
        Strategy.Order o=Strategy.decide(at(230,250,1,2),null,List.of(m(225,245),m(60,40),m(80,30),m(100,100)),false,NO,-1);
        assertEquals(Strategy.FIGHT,o.kind);assertTrue(o.text.contains("友 3 敵 1"));
    }
    @Test public void manyMissingPlaysSafe(){
        Strategy.Order o=Strategy.decide(at(230,250,0,0),null,List.of(m(60,40),m(80,30)),false,NO,-1);
        assertEquals(Strategy.SAFE,o.kind);assertTrue(o.text.contains("3 人沒露面"));
    }
    @Test public void enemiesFarAwayPush(){
        Strategy.Order o=Strategy.decide(at(230,250,0,0),null,List.of(m(30,40),m(60,30),m(40,90),m(100,60),m(120,30)),false,NO,-1);
        assertEquals(Strategy.PUSH,o.kind);
    }
    @Test public void behindInGoldPlaysSafe(){
        Strategy.Order o=Strategy.decide(at(230,250,0,0),null,List.of(m(200,220),m(180,200),m(150,150),m(140,160),m(160,140)),false,-3500,-1);
        assertEquals(Strategy.SAFE,o.kind);assertTrue(o.text.contains("經濟落後"));
    }
    @Test public void holdsCalmOrderButLetsUrgentThrough(){
        Strategy s=new Strategy();
        List<MapAlerts.Mark> far=List.of(m(30,40),m(60,30),m(40,90),m(100,60),m(120,30));
        assertEquals(Strategy.PUSH,s.update(at(230,250,0,0),null,far,false,NO,-1,0).kind);
        assertTrue(s.speak);
        // 1 秒後變成較不緊急的吃兵：維持推線
        assertEquals(Strategy.PUSH,s.update(at(230,250,0,0),null,List.of(m(200,220),m(180,200),m(150,150),m(140,160),m(160,140)),false,NO,-1,1000).kind);
        // 撤退立刻蓋掉
        Focus.Threat t=new Focus.Threat(3,Focus.APPROACH,"右方敵人正過來","");
        assertEquals(Strategy.RETREAT,s.update(at(230,250,1,0),t,far,false,NO,-1,1500).kind);
    }

    @Test public void buildAdviceCountsDamageAndHealing(){
        String[] foes={"阿璃","維迦","索拉卡","伊芙琳","賈克斯"};
        String[] roles={"mage","mage","support","assassin","fighter"};
        String a=Build.advice("marksman",foes,roles);
        assertTrue(a,a.contains("AP 4、AD 1"));
        assertTrue(a,a.contains("魔抗"));
        assertTrue(a,a.contains("重傷")&&a.contains("索拉卡"));
        assertEquals("",Build.advice("marksman",new String[]{"阿璃","待確認","待確認","待確認",null},roles));
    }
}
