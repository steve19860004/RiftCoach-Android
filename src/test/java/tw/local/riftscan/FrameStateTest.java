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
        assertEquals(FrameState.Kind.OUTSIDE,s.observe(true,false,false,false));
    }
}
