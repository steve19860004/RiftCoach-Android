package tw.local.riftscan;

import org.junit.Test;
import static org.junit.Assert.*;

public class FrameStateTest {
    @Test public void transitionsRequireEvidenceAndDebounceDraft(){
        FrameState s=new FrameState();
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(false,false,false,true));
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(true,false,false,true));
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(true,false,false,true));
        assertEquals(FrameState.Kind.DRAFT_CANDIDATE,s.observe(true,false,false,true));
        assertEquals(FrameState.Kind.SCOREBOARD,s.observe(true,true,false,true));
        assertEquals(FrameState.Kind.HUD,s.observe(true,false,true,true));
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(false,false,false,true));
        assertEquals(FrameState.Kind.UNSUPPORTED_GEOMETRY,s.observe(true,false,false,false));
    }
    @Test public void diagnosticLabelsKeepDraftTentativeAndHandleUnknownValues(){
        assertEquals("對局畫面",FrameState.diagnosticLabel("HUD"));
        assertEquals("記分板",FrameState.diagnosticLabel("SCOREBOARD"));
        assertEquals("疑似選角",FrameState.diagnosticLabel("DRAFT_CANDIDATE"));
        assertEquals("畫面比例不支援",FrameState.diagnosticLabel("UNSUPPORTED_GEOMETRY"));
        assertEquals("等待辨識",FrameState.diagnosticLabel("OUTSIDE"));
        assertEquals("等待辨識",FrameState.diagnosticLabel("UNKNOWN"));
    }
    @Test public void scoreboardTakesPriorityOverHudAndClearsDraftEvidence(){
        FrameState s=new FrameState();
        s.observe(true,false,false,true);
        s.observe(true,false,false,true);
        assertEquals(FrameState.Kind.SCOREBOARD,s.observe(true,true,true,true));
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(true,false,false,true));
    }
    @Test public void interruptedCaptureBreaksTheDraftEvidenceStreak(){
        FrameState s=new FrameState();
        s.observe(true,false,false,true);
        s.observe(true,false,false,true);
        s.captureInterrupted();
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(true,false,false,true));
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(true,false,false,true));
        assertEquals(FrameState.Kind.DRAFT_CANDIDATE,s.observe(true,false,false,true));
        s.captureInterrupted();
        assertEquals(FrameState.Kind.OUTSIDE,s.current());

        s.observe(true,false,true,true);
        s.captureInterrupted();
        assertEquals(FrameState.Kind.HUD,s.current());
    }
}
