package tw.local.riftscan;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FocusTest {
    static final int W=MapAlerts.W,H=MapAlerts.H;
    static MapAlerts.Mark m(int x,int y){return new MapAlerts.Mark(x,y,22);}
    /** 在小地圖畫一個「自己」的綠圈。 */
    static int[] withRing(int cx,int cy){
        int[] p=new int[W*H];
        for(int i=0;i<720;i++){double a=i*Math.PI/360;p[(int)Math.round(cy+14*Math.sin(a))*W+(int)Math.round(cx+14*Math.cos(a))]=0xff23ee41;}
        return p;
    }

    @Test public void findsOwnRingAndCamera(){
        MapAlerts.Mark me=Focus.selfRing(withRing(120,150));
        assertNotNull(me);
        assertTrue(Math.abs(me.x-120)<=2&&Math.abs(me.y-150)<=2);
        assertNull(Focus.selfRing(new int[W*H]));
        int[] p=new int[W*H];
        for(int x=60;x<=150;x++){p[80*W+x]=0xffffffff;p[150*W+x]=0xffffffff;}
        for(int y=80;y<=150;y++){p[y*W+60]=0xffffffff;p[y*W+150]=0xffffffff;}
        MapAlerts.Mark cam=Focus.camera(p);
        assertNotNull(cam);
        assertEquals(105,cam.x);assertEquals(115,cam.y);
    }

    /** 敵方紅框（半徑 12）加上指向 angle 的小箭頭（半徑 17～21）。 */
    static void enemy(int[] p,int cx,int cy,double angle){
        for(int i=0;i<360;i++){double a=i*Math.PI/180;p[(int)Math.round(cy+12*Math.sin(a))*W+(int)Math.round(cx+12*Math.cos(a))]=0xffe03030;}
        for(int r=15;r<=21;r++)for(int w=-2;w<=2;w++){
            double a=angle+w*(21-r)*0.02;
            p[(int)Math.round(cy+r*Math.sin(a))*W+(int)Math.round(cx+r*Math.cos(a))]=0xffe03030;
        }
    }

    @Test public void arrowHeading(){
        int[] p=new int[W*H];enemy(p,100,100,Math.PI);   // 朝左
        double h=Focus.heading(p,m(100,100));
        assertFalse(Double.isNaN(h));
        double d=Math.abs(h-Math.PI);assertTrue(""+h,Math.min(d,2*Math.PI-d)<Math.toRadians(20));
        assertTrue(Focus.facing(p,m(100,100),m(50,105)));
        assertFalse(Focus.facing(p,m(100,100),m(150,100)));
        assertTrue(Double.isNaN(Focus.heading(new int[W*H],m(100,100))));
        // 一整片紅色（塔、龍坑）不算箭頭
        int[] noisy=new int[W*H];java.util.Arrays.fill(noisy,0xffe03030);
        assertTrue(Double.isNaN(Focus.heading(noisy,m(100,100))));
    }

    @Test public void facingEnemyAlertsFromOneFrame(){
        int[] p=withRing(120,150);enemy(p,180,150,Math.PI);
        Focus f=new Focus();
        Focus.Threat t=f.update(List.of(m(180,150)),List.of(),p,1000,null,false,null,-1);
        assertNotNull(t);assertEquals(0,t.kind);assertEquals(2,t.level);
        assertFalse(t.approachMotionConfirmed);
        assertTrue(ThreatConfidence.labelFor(t,null,List.of(),List.of()).contains("依方向箭頭推估"));
        assertTrue(t.text,t.text.startsWith("右方"));
        int[] q=withRing(120,150);enemy(q,180,150,0);   // 背對我
        assertNull(new Focus().update(List.of(m(180,150)),List.of(),q,1000,null,false,null,-1));
    }

    @Test public void directions(){
        MapAlerts.Mark me=m(100,100);
        assertEquals("右",Focus.dir(me,m(140,100)));
        assertEquals("左上",Focus.dir(me,m(70,70)));
        assertEquals("下",Focus.dir(me,m(100,150)));
    }

    @Test public void approachingEnemyRaisesAlert(){
        Focus f=new Focus();int[] p=withRing(120,150);
        assertNull(f.update(List.of(m(190,150)),List.of(),p,1000,null,false,null,300));
        assertNull(f.update(List.of(m(180,150)),List.of(),p,1700,null,false,null,301));
        Focus.Threat t=f.update(List.of(m(165,150)),List.of(),p,2400,null,false,null,302);
        assertNotNull(t);
        assertEquals(0,t.kind);
        assertTrue(t.text,t.text.startsWith("右方"));
        assertTrue(t.level==3&&t.speak);
        assertTrue(t.approachMotionConfirmed);
        assertTrue(ThreatConfidence.labelFor(t,null,List.of(),List.of()).contains("連續畫面確認逼近"));
        // 6 秒內同類不再播語音
        Focus.Threat again=f.update(List.of(m(150,150)),List.of(),p,3100,null,false,null,303);
        assertNotNull(again);assertFalse(again.speak);
    }

    @Test public void approachRequiresTheSameMarkerAcrossAllThreeFrames(){
        Focus f=new Focus();int[] p=withRing(120,150);
        f.update(List.of(m(210,150)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(m(180,150),m(214,150)),List.of(),p,1700,null,false,null,-1);
        Focus.Threat result=f.update(List.of(m(170,150)),List.of(),p,2400,null,false,null,-1);
        assertTrue(result==null||result.kind!=Focus.APPROACH);
    }

    @Test public void confirmedApproachWinsOverAnEquallySevereCount(){
        Focus f=new Focus();int[] p=withRing(120,150);
        MapAlerts.Mark stationary=m(120,210);
        f.update(List.of(m(190,150),stationary),List.of(),p,1000,null,false,null,-1);
        Focus.Threat count=f.update(List.of(m(180,150),stationary),List.of(),p,1700,null,false,null,-1);
        assertEquals(Focus.COUNT,count.kind);
        assertEquals(3,count.level);
        Focus.Threat approach=f.update(List.of(m(165,150),stationary),List.of(),p,2400,null,false,null,-1);
        assertEquals(Focus.APPROACH,approach.kind);
        assertEquals(3,approach.level);
        assertTrue(approach.approachMotionConfirmed);
    }

    @Test public void skippedThreatAnalysisStillKeepsPixelsAlignedWithMarkers(){
        Focus f=new Focus();
        f.update(List.of(),List.of(),withRing(120,150),1000,null,false,null,-1);
        int[] base=withRing(25,258);
        MapAlerts.Mark foe=m(40,230);
        assertNull(f.update(List.of(foe),List.of(),base,1700,null,false,null,-1));
        assertArrayEquals(base,f.prevPixels);
        assertNotSame(base,f.prevPixels);
    }

    @Test public void skippedThreatAnalysisDoesNotInheritAnUnrelatedMarkersAge(){
        Focus f=new Focus();
        f.update(List.of(m(180,150)),List.of(),withRing(120,150),1000,null,false,null,-1);
        assertEquals(List.of(1000L),f.prevSince);
        assertNull(f.update(List.of(m(40,230)),List.of(),withRing(25,258),1700,null,false,null,-1));
        assertEquals(List.of(1700L),f.prevSince);
    }

    @Test public void onePreviousMarkerCannotGiveItsAgeToTwoCurrentEnemies(){
        Focus f=new Focus();int[] p=withRing(120,150);
        f.update(List.of(m(180,150)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(m(175,150),m(198,150)),List.of(),p,1700,null,false,null,-1);
        assertEquals(List.of(1000L,1700L),f.prevSince);
    }

    @Test public void standingEnemyIsNotApproach(){
        Focus f=new Focus();int[] p=withRing(120,150);
        for(long t=1000;t<=4000;t+=700){
            Focus.Threat th=f.update(List.of(m(180,150)),List.of(),p,t,null,false,null,300);
            assertTrue(th==null||th.kind!=0);
        }
    }

    @Test public void outnumberedAndAllies(){
        Focus f=new Focus();int[] p=withRing(120,150);
        Focus.Threat t=f.update(List.of(m(160,140),m(150,180)),List.of(),p,1000,null,false,null,-1);
        assertEquals(3,t.level);assertEquals(3,t.kind);
        f=new Focus();
        t=f.update(List.of(m(160,140),m(150,180)),List.of(m(120,150),m(100,130),m(90,170)),p,1000,null,false,null,-1);
        assertNull(t);
        assertEquals(2,f.alliesNear);
    }

    @Test public void outnumberedVoiceWaitsUntilTheFullCountIsConfirmed(){
        Focus f=new Focus();int[] p=withRing(120,150);
        MapAlerts.Mark first=m(160,140),second=m(150,180);
        List<MapAlerts.Mark> both=List.of(first,second);
        f.update(List.of(first),List.of(),p,1000,null,false,null,-1);
        Focus.Threat provisional=f.update(both,List.of(),p,1700,null,false,null,-1);
        assertEquals(Focus.COUNT,provisional.kind);
        assertFalse(provisional.enemyCountConfirmed);
        assertFalse(provisional.speak);
        Focus.Threat confirmed=f.update(both,List.of(),p,2400,null,false,null,-1);
        assertEquals(Focus.COUNT,confirmed.kind);
        assertTrue(confirmed.enemyCountConfirmed);
        assertTrue(confirmed.speak);
        Focus.Threat coolingDown=f.update(both,List.of(),p,3100,null,false,null,-1);
        assertTrue(coolingDown.enemyCountConfirmed);
        assertFalse(coolingDown.speak);
        assertFalse(f.update(both,List.of(),p,9000,null,false,null,-1).speak);
        assertTrue(f.update(both,List.of(),p,9700,null,false,null,-1).speak);
    }

    @Test public void ambiguousMatchesDoNotConfirmTheEnemyCount(){
        Focus f=new Focus();int[] p=withRing(120,150);
        List<MapAlerts.Mark> ambiguous=List.of(m(170,140),m(170,160));
        List<MapAlerts.Mark> stable=List.of(m(160,150),m(180,150));
        f.update(ambiguous,List.of(),p,1000,null,false,null,-1);
        Focus.Threat unresolved=f.update(stable,List.of(),p,1700,null,false,null,-1);
        assertEquals(Focus.COUNT,unresolved.kind);
        assertFalse(unresolved.enemyCountConfirmed);
        assertFalse(unresolved.speak);
        Focus.Threat confirmed=f.update(stable,List.of(),p,2400,null,false,null,-1);
        assertTrue(confirmed.enemyCountConfirmed);
        assertTrue(confirmed.speak);
    }

    @Test public void vanishedEnemyIdentityComesFromTheLastVisibleFrame(){
        Focus f=new Focus();
        f.enemyNames[0]="測試英雄";
        int[] visible=withRing(120,150),hidden=withRing(120,150);
        visible[0]=0xff123456;
        f.update(List.of(m(180,150)),List.of(),visible,1000,null,false,null,-1);
        Focus.Threat threat=f.update(List.of(),List.of(),hidden,1700,null,false,
            (pixels,mark)->pixels[0]==0xff123456?0:-1,-1);
        assertNotNull(threat);
        assertEquals(Focus.VANISH,threat.kind);
        assertTrue(threat.text.startsWith("測試英雄"));
    }

    @Test public void vanishedEnemyDoesNotBorrowAnotherMarkersMotion(){
        Focus f=new Focus();int[] p=withRing(120,150);
        f.update(List.of(m(210,150)),List.of(),p,1000,null,false,null,-1);
        MapAlerts.Mark vanished=m(180,150);
        f.update(List.of(vanished,m(214,150)),List.of(),p,1700,null,false,null,-1);
        f.update(List.of(),List.of(),p,2400,null,false,null,-1);
        Focus.Gone track=f.gone.stream().filter(g->g.at==vanished).findFirst().orElseThrow();
        assertFalse(track.toward);
        assertNull(Focus.predict(track,2400));
    }

    @Test public void vanishedEnemyTowardMe(){
        Focus f=new Focus();int[] p=withRing(120,150);
        f.update(List.of(m(220,150)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(m(212,150)),List.of(),p,1700,null,false,null,-1);
        Focus.Threat t=f.update(List.of(),List.of(),p,2400,null,false,null,-1);
        assertNotNull(t);assertEquals(1,t.kind);assertEquals(2,t.level);
        assertTrue(t.text,t.text.contains("右方消失")&&t.text.contains("推估約"));
        assertTrue(t.speak);   // 等級 2 也會播語音
        for(long now=3100;now<=10100;now+=700)assertNotNull(f.update(List.of(),List.of(),p,now,null,false,null,-1));
        assertNull(f.update(List.of(),List.of(),p,10800,null,false,null,-1));
    }

    @Test public void reappearingEnemyClearsVanish(){
        Focus f=new Focus();int[] p=withRing(120,150);
        f.update(List.of(m(200,150)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(),List.of(),p,1700,null,false,null,-1);
        assertFalse(f.gone.isEmpty());
        f.update(List.of(m(205,152)),List.of(),p,2400,null,false,null,-1);
        assertTrue(f.gone.isEmpty());
    }

    @Test public void junglerHeadingMyWay(){
        Focus f=new Focus();int[] p=withRing(120,150);Field jg=new Field();
        jg.sight(60,100,5,1000);jg.sight(70,108,5,2000);
        Focus.Threat t=f.update(List.of(),List.of(),p,6000,jg,false,null,-1);
        assertNotNull(t);assertEquals(2,t.kind);assertEquals(2,t.level);
        assertTrue(t.text,t.text.contains("正往你這邊"));
        // 低血量升一級
        f=new Focus();
        t=f.update(List.of(),List.of(),p,6000,jg,true,null,-1);
        assertEquals(3,t.level);assertTrue(t.text.startsWith("低血量"));
    }

    @Test public void laneOpponentIsNotAmbush(){
        Focus f=new Focus();int[] p=withRing(120,150);
        // 對線敵人在 55～70 px 前後晃 10 秒：超過 8 秒後不再當成「接近」
        int[] xs={190,185,180,178,182,176,180,175,184,178,182,176,180,175,182,177};
        long now=1000;
        for(int i=0;i<xs.length;i++,now+=700){
            Focus.Threat th=f.update(List.of(m(xs[i],150)),List.of(),p,now,null,false,null,-1);
            if(now-1000>=8000)assertTrue("t="+now,th==null||th.kind!=0);
        }
        // 他退出去後消失（不是往我這邊）：不提醒
        f.update(List.of(m(190,150)),List.of(),p,now,null,false,null,-1);now+=700;
        Focus.Threat gone=f.update(List.of(),List.of(),p,now,null,false,null,-1);now+=700;
        assertTrue(gone==null||gone.kind!=1);
        // 真的衝進來（40 px 內）照樣提醒
        f=new Focus();now=1000;
        for(int i=0;i<xs.length;i++,now+=700)f.update(List.of(m(xs[i],150)),List.of(),p,now,null,false,null,-1);
        f.update(List.of(m(165,150)),List.of(),p,now,null,false,null,-1);now+=700;
        Focus.Threat dive=f.update(List.of(m(152,150)),List.of(),p,now,null,false,null,-1);
        assertNotNull(dive);assertEquals(0,dive.kind);
    }

    @Test public void predictsVanishedEnemyArrival(){
        Focus f=new Focus();int[] p=withRing(120,150);
        f.update(List.of(m(220,150)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(m(212,150)),List.of(),p,1700,null,false,null,-1);
        Focus.Threat t=null;
        for(long now=2400;now<=7400;now+=700)t=f.update(List.of(),List.of(),p,now,null,false,null,-1);
        assertNotNull(t);assertEquals(3,t.level);
        assertTrue(t.text,t.text.contains("身邊草叢")||t.text.contains("推估約"));
    }

    @Test public void earlyWarningWithEta(){
        Focus f=new Focus();int[] p=withRing(120,150);
        // 115 px 外每 0.7 秒走 6 px：以前不會報，現在先報「約 N 秒到」
        assertNull(f.update(List.of(m(240,150)),List.of(),p,1000,null,false,null,-1));
        assertNull(f.update(List.of(m(234,150)),List.of(),p,1700,null,false,null,-1));
        Focus.Threat t=f.update(List.of(m(228,150)),List.of(),p,2400,null,false,null,-1);
        assertNotNull(t);assertEquals(0,t.kind);
        assertTrue(t.text,t.text.contains("秒到"));
        // 兩個敵人同時朝我走：直接最高級
        f=new Focus();
        f.update(List.of(m(200,150),m(120,60)),List.of(),p,1000,null,false,null,-1);
        f.update(List.of(m(192,150),m(120,68)),List.of(),p,1700,null,false,null,-1);
        t=f.update(List.of(m(184,150),m(120,76)),List.of(),p,2400,null,false,null,-1);
        assertNotNull(t);assertEquals(3,t.level);assertTrue(t.text,t.text.startsWith("2 名敵人"));
    }

    @Test public void allyFightElsewhere(){
        Focus f=new Focus();int[] p=withRing(120,150);
        // 上路 1 對 1（2 人）不算開戰
        List<MapAlerts.Mark> red=List.of(m(200,60)),blue=List.of(m(120,150),m(190,62));
        assertNull(f.update(red,blue,p,1000,null,false,null,-1));
        assertNull(f.update(red,blue,p,1700,null,false,null,-1));
        // 敵方打野加入、我方也來一人：4 人，開戰提醒
        Focus.Threat t=f.update(List.of(m(200,60),m(205,70)),List.of(m(120,150),m(190,62),m(195,55)),p,2400,null,false,null,-1);
        assertNotNull(t);assertEquals(Focus.FIGHT,t.kind);assertEquals(2,t.level);
        assertTrue(t.text,t.text.contains("開戰")&&t.text.contains("友 2、敵 2")&&t.text.contains("可以去支援"));
        assertTrue(t.speak);
        // 之後幾秒繼續顯示，但不再重播
        Focus.Threat again=f.update(List.of(m(200,60),m(205,70)),List.of(m(120,150),m(190,62),m(195,55)),p,3100,null,false,null,-1);
        assertNotNull(again);assertEquals(Focus.FIGHT,again.kind);assertFalse(again.speak);
    }

    @Test public void quietInBaseOrWithoutPosition(){
        Focus f=new Focus();
        assertNull(f.update(List.of(m(160,140),m(150,180)),List.of(),new int[W*H],1000,null,false,null,-1));
        assertNull(f.me);
        f=new Focus();
        assertNull(f.update(List.of(m(40,230)),List.of(),withRing(25,258),1000,null,false,null,-1));
    }

    @Test public void namesTheEnemyAndFindsLaneFoe(){
        Focus f=new Focus();int[] p=withRing(30,60);   // 上路
        f.enemyNames=new String[]{"劫","布里茨","待確認","燼","趙信"};
        Focus.Namer namer=(px,mark)->0;
        for(int i=0;i<6;i++)f.update(List.of(m(40,30)),List.of(),p,1000+i*700,null,false,namer,90+i);
        assertEquals(0,f.laneFoe());
        f=new Focus();f.enemyNames=new String[]{"劫","","","",""};
        f.update(List.of(m(190,150)),List.of(),withRing(120,150),1000,null,false,namer,-1);
        f.update(List.of(m(180,150)),List.of(),withRing(120,150),1700,null,false,namer,-1);
        Focus.Threat t=f.update(List.of(m(165,150)),List.of(),withRing(120,150),2400,null,false,namer,-1);
        assertTrue(t.text,t.text.contains("劫"));
    }

    @Test public void rankDependsOnMyRole(){
        String[] foes={"燼","劫","墨菲特","索拉卡","達瑞斯"};
        String[] roles={"marksman","assassin","tank","support","fighter"};
        List<String> forAdc=Focus.rank("marksman",foes,roles);
        assertEquals(2,forAdc.size());
        assertTrue(forAdc.contains("劫")&&forAdc.contains("墨菲特"));
        List<String> forTank=Focus.rank("tank",foes,roles);
        assertFalse(forTank.contains("劫"));
        assertTrue(Focus.rank("mage",new String[]{"待確認","",null},new String[]{"","",""}).isEmpty());
    }

    /** 2026-12-08 實機截圖：自己在泉水，綠框一半在小地圖左緣外。 */
    @Test public void selfRingAtMapEdge()throws Exception{
        byte[] b=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/test/resources/map_base.rgb"));
        int[] p=new int[MapAlerts.W*MapAlerts.H];
        for(int i=0;i<p.length;i++)p[i]=0xff000000|(b[i*3]&255)<<16|(b[i*3+1]&255)<<8|(b[i*3+2]&255);
        MapAlerts.Mark me=Focus.selfRing(p);
        assertNotNull(me);
        assertEquals(10,me.x,4);assertEquals(246,me.y,4);
    }
}
