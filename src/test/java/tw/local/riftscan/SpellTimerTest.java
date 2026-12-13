package tw.local.riftscan;

import org.junit.Test;
import static org.junit.Assert.*;

public class SpellTimerTest {
    static final int W=1100,H=500;

    /** 畫一個彩色圖示，從 12 點鐘順時針 grey 比例的扇形反灰。 */
    static void icon(int[] p,int cx,int cy,double grey,boolean ccw){
        for(int y=-11;y<=11;y++)for(int x=-11;x<=11;x++){
            if(x*x+y*y>121)continue;
            double a=Math.atan2(x,-y);if(a<0)a+=2*Math.PI;   // 0 在 12 點鐘，順時針增加
            if(ccw)a=(2*Math.PI-a)%(2*Math.PI);
            boolean g=a<grey*2*Math.PI;
            int r=230,gg=200,b=40;   // 黃色
            if(((x+y)&3)==0){r=60;gg=120;b=230;}   // 一點藍色紋路
            if(g){int v=(r*30+gg*59+b*11)/100/2;r=gg=b=v;}
            p[(cy+y)*W+cx+x]=0xff000000|r<<16|gg<<8|b;
        }
    }

    @Test public void measuresSweep(){
        for(double f:new double[]{0,.25,.5,.8}){
            int[] p=new int[W*H];icon(p,552,126,f,false);
            double m=SpellTimer.sweep(p,W,552,126,SpellTimer.R);
            assertEquals("f="+f,f,m,.06);
        }
        int[] p=new int[W*H];icon(p,552,126,.4,true);   // 反方向轉也算得出比例
        assertEquals(.4,SpellTimer.sweep(p,W,552,126,SpellTimer.R),.06);
        int[] all=new int[W*H];icon(all,552,126,1,false);
        assertEquals(1,SpellTimer.sweep(all,W,552,126,SpellTimer.R),.01);
    }

    @Test public void countsDownAndUsesMeasuredRate(){
        SpellTimer s=new SpellTimer();
        int[] p=new int[W*H];icon(p,552,126+68*2,0,false);
        s.flashRef=Jungle.patch(p,W,552,126+68*2,1);   // 用亮的圖示當樣本
        s.names[2]="阿璃";
        assertEquals(1,s.board(p,W,1000));             // 開局記分板：閃現亮著，記住在上格
        assertEquals(0,s.left(2,1000));
        int[] q=new int[W*H];icon(q,552,126+68*2,.5,false);
        assertEquals(1,s.board(q,W,10000));
        assertEquals(75,s.left(2,10000),2);           // 一半 × 150 秒
        assertTrue(s.line(10000),s.line(10000).startsWith("對面閃現（約）：阿璃"));
        // 30 秒後再開一次記分板：比例 0.5 → 0.25，轉速顯示總冷卻 120 秒（有減冷卻）
        int[] r=new int[W*H];icon(r,552,126+68*2,.25,false);
        s.board(r,W,40000);
        assertEquals(120,s.measured[2],10);
        assertEquals(30,s.left(2,40000),3);
        assertFalse(s.line(40000).contains("約"));
        assertEquals(-1,s.justReady(60000));
        assertEquals(2,s.justReady(71000));
        assertEquals(-1,s.justReady(72000));
        assertEquals(0,s.left(2,72000));
    }

    @Test public void noTemplateMeansNoTimer(){
        SpellTimer s=new SpellTimer();
        int[] q=new int[W*H];icon(q,552,126,.5,false);
        assertEquals(0,s.board(q,W,0));
        assertEquals("",s.line(0));
    }
    /** 2026-12-07 實機記分板截圖（2376 × 1080 縮成 1100 × 500）的敵方召喚師技能欄，x 520～590、y 100～450。 */
    static int[] realBoard()throws Exception{return rgb("board_spells.rgb");}
    static int[] rgb(String file)throws Exception{
        // 原始 RGB 位元組（70 × 350），不用 javax.imageio：Android 單元測試編譯時沒有它
        byte[] b=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/test/resources/"+file));
        int w=70,h=b.length/3/w;
        int[] p=new int[W*H];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int k=(y*w+x)*3;p[(100+y)*W+520+x]=0xff000000|(b[k]&255)<<16|(b[k+1]&255)<<8|(b[k+2]&255);}
        return p;
    }
    static int[] flashBin()throws Exception{
        byte[] b=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/main/res/raw/flash.bin"));
        int[] r=new int[b.length];for(int i=0;i<b.length;i++)r[i]=b[i]&255;return r;
    }

    @Test public void realScoreboardAllFlashReady()throws Exception{
        SpellTimer s=new SpellTimer();s.flashRef=flashBin();
        int[] p=realBoard();
        assertEquals(5,s.board(p,W,1000));
        for(int i=0;i<5;i++){assertEquals("row "+i,1,s.slotOf[i]);assertEquals(0,s.left(i,1000));}
        for(int i=0;i<5;i++)assertEquals("row "+i,0,SpellTimer.sweep(p,W,SpellTimer.X,SpellTimer.Y0+SpellTimer.ROW*i+SpellTimer.SLOT,SpellTimer.R),.03);
    }

    @Test public void realIconGreyedSector()throws Exception{
        SpellTimer s=new SpellTimer();s.flashRef=flashBin();
        int[] p=realBoard();
        s.board(p,W,1000);   // 先認到閃現在下格
        int cx=SpellTimer.X,cy=SpellTimer.Y0+SpellTimer.ROW*1+SpellTimer.SLOT;
        for(int y=-12;y<=12;y++)for(int x=-12;x<=12;x++){
            double a=Math.atan2(x,-y);if(a<0)a+=2*Math.PI;
            if(a<.6*2*Math.PI){int c=p[(cy+y)*W+cx+x];int v=(((c>>16)&255)*30+((c>>8)&255)*59+(c&255)*11)/100*6/10;p[(cy+y)*W+cx+x]=0xff000000|v<<16|v<<8|v;}
        }
        assertEquals(.6,SpellTimer.sweep(p,W,cx,cy,SpellTimer.R),.06);
        s.board(p,W,5000);
        assertEquals(90,s.left(1,5000),9);
        assertEquals(0,s.left(0,5000));
    }

    /** 2026-12-08 實機：第 4 列（尤娜拉）陣亡，兩個召喚師技能都整個反灰，不能當成剛交閃現。 */
    @Test public void deadEnemyIsNotFlashUsed()throws Exception{
        SpellTimer s=new SpellTimer();s.flashRef=flashBin();
        s.board(realBoard(),W,0);             // 這局之前已認到每列閃現在哪一格
        int[] p=rgb("board_dead.rgb");
        s.board(p,W,1000);
        for(int i=0;i<5;i++)if(i!=3)assertEquals("row "+i,0,s.left(i,1000));
        assertTrue(s.left(3,1000)<=0);
        assertEquals("",s.line(1000));
    }
    @Test public void ignoresOneFrameSpikeButAcceptsConfirmedNewCycle(){
        SpellTimer timer=new SpellTimer();
        int cy=SpellTimer.Y0+SpellTimer.ROW*1;
        int[] ready=new int[W*H];icon(ready,SpellTimer.X,cy,0,false);
        timer.flashRef=Jungle.patch(ready,W,SpellTimer.X,cy,1);
        assertEquals(1,timer.board(ready,W,1000));
        int[] first=new int[W*H];icon(first,SpellTimer.X,cy,.5,false);
        assertEquals(1,timer.board(first,W,10000));
        int before=timer.left(1,10000);
        assertTrue(before>=70&&before<=80);
        int[] suspicious=new int[W*H];icon(suspicious,SpellTimer.X,cy,.84,false);
        timer.board(suspicious,W,11000);
        assertEquals(before-1,timer.left(1,11000),2);
        timer.board(suspicious,W,12000);
        assertTrue("new cycle accepted",timer.left(1,12000)>before+30);
        assertEquals(0,timer.pendingCycle[1]);
    }

}
