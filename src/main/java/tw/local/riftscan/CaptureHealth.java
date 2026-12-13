package tw.local.riftscan;

/** Immutable-friendly counters for overlay/screenshot diagnostics (all times elapsedRealtime). */
final class CaptureHealth {
    int successes, failures, consecutiveFailures, staleFrames, consecutiveStaleFrames;
    long lastSuccessAt=-1, lastFailureAt=-1, lastLatencyMs=-1;
    int lastFailureCode=-1;
    private long minimapSamples, minimapTotalMs, minimapLastMs, minimapCacheHits;
    void minimapProcessed(long durationMs,boolean cacheHit){
        minimapLastMs=Math.max(0,durationMs);
        minimapTotalMs+=minimapLastMs;
        minimapSamples++;
        if(cacheHit)minimapCacheHits++;
    }
    String minimapTiming(){
        if(minimapSamples==0)return "等待小地圖處理";
        return "小地圖裁切與辨識｜最近 "+minimapLastMs+" 毫秒｜平均 "+
            minimapTotalMs/minimapSamples+" 毫秒（"+minimapSamples+" 張，重用辨識 "+minimapCacheHits+" 張）";
    }
    void success(long now,long latency) {
        successes++;consecutiveFailures=0;consecutiveStaleFrames=0;lastSuccessAt=now;lastLatencyMs=Math.max(0,latency);
        lastFailureCode=-1;
    }
    void failure(long now,int code) {
        failures++;consecutiveFailures++;lastFailureAt=now;lastFailureCode=code;
    }
    void stale(){staleFrames++;consecutiveStaleFrames++;}
    String status(long now,boolean gameForeground,boolean captureEnabled,boolean bubbleVisible,boolean voiceOnly){
        if(!gameForeground)return "遊戲不在前景，浮窗會隱藏";
        if(!captureEnabled)return "畫面擷取已關閉：只顯示手動計時";
        if(voiceOnly)return "純語音模式：文字浮窗不會出現";
        if(consecutiveFailures>=3)return "截圖連續失敗 "+consecutiveFailures+" 次（代碼 "+lastFailureCode+"）";
        if(consecutiveStaleFrames>=3)return "截圖連續逾時 "+consecutiveStaleFrames+" 次（已捨棄舊畫面）";
        if(consecutiveFailures+consecutiveStaleFrames>=3)
            return "截圖連續未取得可用畫面｜失敗 "+consecutiveFailures+" 次、逾時 "+consecutiveStaleFrames+" 次";
        if(lastSuccessAt<0)return "尚未成功擷取遊戲畫面";
        if(now-lastSuccessAt>10000)return "最近成功截圖已超過 10 秒";
        if(!bubbleVisible)return "畫面擷取正常，但主浮窗尚未建立";
        return "正常｜擷取 "+successes+" 次｜最後耗時 "+lastLatencyMs+" 毫秒";
    }
}
