package tw.local.riftscan;

import org.junit.Test;
import static org.junit.Assert.*;

public class CaptureHealthTest {
    @Test public void tracksFailureRecoveryAndOverlayStates(){
        CaptureHealth c=new CaptureHealth();
        assertTrue(c.status(0,false,true,false,false).contains("不在前景"));
        assertTrue(c.status(0,true,true,false,true).contains("純語音"));
        assertTrue(c.status(0,true,true,false,false).contains("尚未成功"));
        c.failure(100,3);c.failure(200,3);c.failure(300,3);
        assertEquals(3,c.consecutiveFailures);
        assertTrue(c.status(400,true,true,false,false).contains("連續失敗"));
        c.success(500,123);
        assertEquals(0,c.consecutiveFailures);
        assertTrue(c.status(600,true,true,true,false).contains("正常"));
        assertTrue(c.status(11001,true,true,true,false).contains("超過 10 秒"));
        c.stale();assertEquals(1,c.staleFrames);
    }
    @Test public void repeatedStaleFramesAreReportedAndSuccessClearsWarning(){
        CaptureHealth c=new CaptureHealth();
        c.success(100,20);
        c.stale();c.stale();
        assertTrue(c.status(500,true,true,true,false).contains("正常"));
        c.stale();
        assertTrue(c.status(600,true,true,true,false).contains("連續逾時 3"));
        c.success(700,30);
        assertEquals(0,c.consecutiveStaleFrames);
        assertEquals(3,c.staleFrames);
        assertTrue(c.status(800,true,true,true,false).contains("正常"));
    }
    @Test public void minimapTimingCountsOnlyCompletedMapSamples(){
        CaptureHealth c=new CaptureHealth();
        c.success(100,20);
        assertEquals("等待小地圖處理",c.minimapTiming());
        c.minimapProcessed(8,false);
        c.stale();
        c.minimapProcessed(14,true);
        assertEquals("小地圖裁切與辨識｜最近 14 毫秒｜平均 11 毫秒（2 張，重用辨識 1 張）",c.minimapTiming());
    }
    @Test public void mixedFailuresAndStaleCallbacksReportUnusableCapture(){
        CaptureHealth c=new CaptureHealth();
        c.success(100,20);
        c.failure(200,1);
        c.stale();
        assertTrue(c.status(300,true,true,true,false).contains("正常"));
        c.failure(400,1);
        assertEquals("截圖連續未取得可用畫面｜失敗 2 次、逾時 1 次",
            c.status(500,true,true,true,false));
        c.success(600,30);
        assertTrue(c.status(700,true,true,true,false).contains("正常"));
    }
}
