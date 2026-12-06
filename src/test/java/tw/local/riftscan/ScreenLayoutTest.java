package tw.local.riftscan;

import org.junit.Test;
import static org.junit.Assert.*;

public class ScreenLayoutTest {
    @Test public void preservesOriginalPixels(){
        ScreenLayout g=new ScreenLayout(2376,1080);
        assertTrue(g.nativeLayout());
        assertEquals(0,g.center);
        assertEquals(0,g.right);
    }
    @Test public void edgesAndCenterAreIndependent(){
        int[][] screens={{1920,1080},{2340,1080},{2400,1080},{2520,1080},
                         {3200,1440},{1280,720},{2048,1536},{960,720},{2880,960}};
        for(int[] size:screens){
            ScreenLayout g=new ScreenLayout(size[0],size[1]);
            assertEquals(g.width/2.,g.sourceX(450,g.center),g.scale);
            assertEquals(g.height/2.,g.sourceY(204,true),g.scale);
            assertEquals(44*g.scale,g.sourceX(44,0),.01);
            assertEquals(221*g.scale,g.width-g.sourceX(679,g.right),g.scale);
            assertTrue(g.sourceX(86,g.center)>=0);
            assertTrue(g.sourceX(814,g.center)<=g.width);
            assertTrue(g.sourceY(364,true)<g.height);
            assertTrue(g.sourceX(183,0)<g.width);
            assertEquals(2.2,g.outWidth()/(double)g.height,.002);
        }
    }
    @Test public void exactClockOffsetAt1080p(){
        for(int width:new int[]{1920,2160,2340,2376,2400,2520}){
            ScreenLayout g=new ScreenLayout(width,1080);
            assertEquals(1780,width-596+g.rightOffset());
        }
    }
    @Test public void rejectsPortraitAndBadSizes(){
        assertFalse(ScreenLayout.supported(1080,2400));
        assertFalse(ScreenLayout.supported(0,0));
        assertFalse(ScreenLayout.supported(5000,720));
        assertFalse(ScreenLayout.supported(480,270));
    }
    @Test public void leftAndRightMoveOppositeTheBoardOnNarrowDisplays(){
        ScreenLayout g=new ScreenLayout(1920,1080);
        assertEquals(116,g.sourceX(44,0),1);
        assertEquals(960,g.sourceX(450,g.center),2);
        assertEquals(1336,g.sourceX(679,g.right),2);
    }
}

