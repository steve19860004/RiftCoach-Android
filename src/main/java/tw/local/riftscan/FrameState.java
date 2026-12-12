package tw.local.riftscan;

/** Conservative, template-backed screen-state classification. Never claim draft champion identities. */
final class FrameState {
    enum Kind { OUTSIDE, DRAFT_CANDIDATE, HUD, SCOREBOARD }
    private Kind state=Kind.OUTSIDE;
    private int draftFrames;
    Kind observe(boolean gameForeground,boolean scoreboard,boolean hud,boolean landscape){
        if(!gameForeground || !landscape){draftFrames=0;state=Kind.OUTSIDE;}
        else if(scoreboard){draftFrames=0;state=Kind.SCOREBOARD;}
        else if(hud){draftFrames=0;state=Kind.HUD;}
        else {draftFrames++;state=draftFrames>=3?Kind.DRAFT_CANDIDATE:Kind.OUTSIDE;}
        return state;
    }
    Kind current(){return state;}
    void reset(){state=Kind.OUTSIDE;draftFrames=0;}
}
