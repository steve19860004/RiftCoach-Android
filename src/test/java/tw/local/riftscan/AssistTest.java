package tw.local.riftscan;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** 3.4：具體指令（往哪退）、推估位置、陣亡偵測、龍／巴龍出發時機、閃現冷卻。 */
public class AssistTest {
    static MapAlerts.Mark m(int x,int y){return FocusTest.m(x,y);}

    @Test public void approachSaysWhereToRetreat(){
        Focus f=new Focus();int[] p=FocusTest.withRing(120,150);
        f.update(List.of(m(190,150)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(m(180,150)),List.of(),p,1700,null,false,null,-1);
        Focus.Threat t=f.update(List.of(m(165,150)),List.of(),p,2400,null,false,null,-1);
        assertNotNull(t);
        assertTrue(t.text,t.text.contains("往左"));
        assertTrue(t.voice,t.voice.startsWith("右有人來")&&t.voice.contains("往左"));
        assertTrue(f.rx<0);   // 敵人在右邊，往左退
    }

    @Test public void retreatTowardAllyWhenOnTheWay(){
        Focus f=new Focus();int[] p=FocusTest.withRing(120,150);
        Focus.Threat t=f.update(List.of(m(160,140),m(150,180)),List.of(m(120,150),m(30,160)),p,1000,null,false,null,-1);
        assertNotNull(t);
        assertTrue(t.text,t.text.contains("隊友那邊"));
    }

    @Test public void fightSaysWhichWayToGo(){
        Focus f=new Focus();int[] p=FocusTest.withRing(120,150);
        f.update(List.of(m(200,60)),List.of(m(120,150),m(190,62)),p,1000,null,false,null,-1);
        f.update(List.of(m(200,60)),List.of(m(120,150),m(190,62)),p,1700,null,false,null,-1);
        Focus.Threat t=f.update(List.of(m(200,60),m(205,70)),List.of(m(120,150),m(190,62),m(195,55)),p,2400,null,false,null,-1);
        assertNotNull(t);assertEquals(Focus.FIGHT,t.kind);
        assertTrue(t.text,t.text.contains("往右上走"));
        assertNotNull(f.fightAt);
    }

    @Test public void ghostsFollowVanishedEnemy(){
        Focus f=new Focus();int[] p=FocusTest.withRing(120,150);
        f.update(List.of(m(220,150)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(m(212,150)),List.of(),p,1700,null,false,null,-1);
        f.update(List.of(),List.of(),p,2400,null,false,null,-1);
        f.update(List.of(),List.of(),p,3100,null,false,null,-1);
        assertEquals(1,f.ghosts.size());
        assertTrue("ghost x="+f.ghosts.get(0).x,f.ghosts.get(0).x<212);
    }

    @Test public void detectsDeathWhenRingReappearsInBase(){
        Focus f=new Focus();int[] field=FocusTest.withRing(150,120),base=FocusTest.withRing(25,258),none=new int[MapAlerts.W*MapAlerts.H];
        f.update(List.of(m(190,110)),List.of(),field,1000,null,false,null,-1);
        assertTrue(f.around,f.around.contains("右方"));
        for(long t=1700;t<=9000;t+=700){f.update(List.of(),List.of(),none,t,null,false,null,-1);assertEquals(-1,f.deathAt);}
        f.update(List.of(),List.of(),base,9700,null,false,null,-1);
        assertEquals(1000,f.deathAt);
        assertEquals(MapAlerts.zone(m(150,120)),f.deathZone);
        assertTrue(f.deathNote.contains("右方"));
        // 回城（綠框沒消失就到基地）不算
        f=new Focus();
        f.update(List.of(),List.of(),field,1000,null,false,null,-1);
        f.update(List.of(),List.of(),base,1700,null,false,null,-1);
        assertEquals(-1,f.deathAt);
    }

    @Test public void objectiveLeaveTime(){
        Timing tm=new Timing();MapAlerts.Mark me=m(40,250);   // 左下，離下河道龍坑遠
        Focus.Threat t=tm.objective(me,500,60,-1,2);
        assertNotNull(t);assertEquals(Focus.TIMING,t.kind);
        int walk=(int)Math.round((Focus.dist(me,Timing.PIT_DOWN)-20)/Focus.WALK);
        if(60-walk-Timing.EARLY>0){assertEquals(1,t.level);assertTrue(t.text,t.text.contains("秒後往下河道出發"));assertFalse(t.speak);}
        Focus.Threat go=tm.objective(me,500+60-walk-Timing.EARLY,walk+Timing.EARLY,-1,2);
        assertNotNull(go);assertEquals(2,go.level);assertTrue(go.speak);assertTrue(go.text,go.text.contains("現在往下河道"));
        Focus.Threat again=tm.objective(me,501+60-walk-Timing.EARLY,walk+Timing.EARLY-1,-1,2);
        assertFalse(again.speak);
        // 已經在龍坑旁就不提醒；巴龍在另一邊
        assertNull(tm.objective(m(185,190),500,30,-1,2));
        Focus.Threat baron=tm.objective(m(185,190),500,-1,40,2);
        assertNotNull(baron);assertTrue(baron.text,baron.text.contains("巴龍")&&baron.text.contains("上河道"));
        // 龍坑方向不明：只報時間，45 秒內講一次
        Focus.Threat unknown=tm.objective(me,900,44,-1,0);
        assertTrue(unknown.speak&&unknown.text.startsWith("龍 44 秒後出現"));
        assertFalse(tm.objective(me,901,43,-1,0).speak);
    }

    @Test public void flashCooldown(){
        Timing tm=new Timing();tm.flashCd=150;
        assertEquals(-1,tm.flashLeft(0));
        assertTrue(tm.toggleFlash(1000));
        assertEquals(150,tm.flashLeft(1000));
        assertEquals(100,tm.flashLeft(51000));
        assertFalse(tm.flashReady(51000));
        assertTrue(tm.flashReady(151000));
        assertFalse(tm.flashReady(152000));
        // 按錯：3 秒內再按取消
        assertTrue(tm.toggleFlash(200000));assertFalse(tm.toggleFlash(201000));assertEquals(-1,tm.flashLeft(202000));
    }
}
