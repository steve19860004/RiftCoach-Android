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
}
