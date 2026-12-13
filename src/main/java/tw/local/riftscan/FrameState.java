package tw.local.riftscan;

/** Conservative, template-backed screen-state classification. Never claim draft champion identities. */
final class FrameState {
    enum Kind { OUTSIDE, DRAFT_CANDIDATE, HUD, SCOREBOARD, UNSUPPORTED_GEOMETRY }
    static String diagnosticLabel(String storedKind){
        if(storedKind==null)return "等待辨識";
        switch(storedKind){
            case "HUD":return "對局畫面";
            case "SCOREBOARD":return "記分板";
            case "DRAFT_CANDIDATE":return "疑似選角";
            case "UNSUPPORTED_GEOMETRY":return "畫面比例不支援";
            default:return "等待辨識";
        }
    }
    private Kind state=Kind.OUTSIDE;
    private int draftFrames;
    Kind observe(boolean gameForeground,boolean scoreboard,boolean hud,boolean landscape){
        if(!gameForeground){draftFrames=0;state=Kind.OUTSIDE;}
        else if(!landscape){draftFrames=0;state=Kind.UNSUPPORTED_GEOMETRY;}
        else if(scoreboard){draftFrames=0;state=Kind.SCOREBOARD;}
        else if(hud){draftFrames=0;state=Kind.HUD;}
        else {draftFrames++;state=draftFrames>=3?Kind.DRAFT_CANDIDATE:Kind.OUTSIDE;}
        return state;
    }
    void captureInterrupted(){
        draftFrames=0;
        if(state==Kind.DRAFT_CANDIDATE)state=Kind.OUTSIDE;
    }
    Kind current(){return state;}
    void reset(){state=Kind.OUTSIDE;draftFrames=0;}
}
