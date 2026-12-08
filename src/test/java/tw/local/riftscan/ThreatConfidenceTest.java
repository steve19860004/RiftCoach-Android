package tw.local.riftscan;

import org.junit.Test;
import static org.junit.Assert.*;

public class ThreatConfidenceTest {
    @Test public void confidenceNeedsIndependentEvidence(){
        assertEquals(21,ThreatConfidence.fromMark(21,false,false));
        assertEquals(81,ThreatConfidence.fromMark(21,true,true));
        assertFalse(ThreatConfidence.maySpeak(2,100));
        assertFalse(ThreatConfidence.maySpeak(3,40));
        assertTrue(ThreatConfidence.maySpeak(3,81));
    }
}
