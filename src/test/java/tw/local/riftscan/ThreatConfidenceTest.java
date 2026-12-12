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
    @Test public void evidenceKeepsSeverityIndependentOfVisionConfidence(){
        MapAlerts.Mark me=new MapAlerts.Mark(120,150,0);
        MapAlerts.Mark foe=new MapAlerts.Mark(180,150,23);
        java.util.List<MapAlerts.Mark> one=java.util.List.of(foe);
        ThreatConfidence.Evidence guess=ThreatConfidence.assess(3,me,one,java.util.List.of());
        assertEquals(23,guess.confidence);
        assertEquals(3,guess.level);
        assertFalse(guess.confirmed);
        assertTrue(guess.label().contains("待確認"));
        ThreatConfidence.Evidence seenTwice=ThreatConfidence.assess(3,me,one,java.util.List.of(new MapAlerts.Mark(183,152,21)));
        assertEquals(58,seenTwice.confidence);
        assertTrue(seenTwice.confirmed);
        assertTrue(seenTwice.label().contains("連續畫面確認"));
        assertEquals(3,seenTwice.level);
    }
    @Test public void distantMarkersDoNotProveLocalDanger(){
        MapAlerts.Mark me=new MapAlerts.Mark(20,250,0);
        MapAlerts.Mark foe=new MapAlerts.Mark(245,20,40);
        ThreatConfidence.Evidence e=ThreatConfidence.assess(2,me,java.util.List.of(foe),java.util.List.of(foe));
        assertEquals(0,e.confidence);
        assertFalse(e.confirmed);
        assertEquals(2,e.level);
    }

    @Test public void inferredThreatsCannotBorrowConfirmationFromVisibleEnemies(){
        MapAlerts.Mark me=new MapAlerts.Mark(120,150,0);
        MapAlerts.Mark otherEnemy=new MapAlerts.Mark(180,150,23);
        java.util.List<MapAlerts.Mark> visible=java.util.List.of(otherEnemy);
        Focus.Threat vanished=new Focus.Threat(3,Focus.VANISH,"","");
        Focus.Threat jungler=new Focus.Threat(2,Focus.JUNGLER,"","");
        assertEquals("危險：高｜消失後位置待確認",
            ThreatConfidence.labelFor(vanished,me,visible,visible));
        assertEquals("危險：中｜依先前目擊推估",
            ThreatConfidence.labelFor(jungler,me,visible,visible));
    }
}
