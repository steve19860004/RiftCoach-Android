package tw.local.riftscan;

import org.junit.Test;
import static org.junit.Assert.*;

public class TeamCompositionTest {
    @Test public void unknownChampionsDoNotProduceUnsupportedAdvice(){
        TeamComposition.Summary x=TeamComposition.analyze(
            new String[]{"tank","","","",""},
            new String[]{"assassin","","","",""});
        assertEquals(1,x.alliesKnown);
        assertEquals(1,x.enemiesKnown);
        assertTrue(x.text.contains("辨識不足"));
    }
    @Test public void assassinsVsRangedRecommendProtectingBackline(){
        TeamComposition.Summary x=TeamComposition.analyze(
            new String[]{"tank","marksman","mage","support","fighter"},
            new String[]{"assassin","assassin","fighter","mage","support"});
        assertEquals(5,x.alliesKnown);
        assertEquals(5,x.enemiesKnown);
        assertTrue(x.text.contains("多名刺客"));
    }
    @Test public void noFrontlineIsWarnedWithoutInventingHeroAbilities(){
        TeamComposition.Summary x=TeamComposition.analyze(
            new String[]{"marksman","mage","mage","support","assassin"},
            new String[]{"tank","fighter","mage","marksman","support"});
        assertTrue(x.text.contains("缺少前排"));
        assertFalse(x.text.contains("未辨識"));
    }
    @Test public void partialOcrIsExplicitlyLabeled(){
        TeamComposition.Summary x=TeamComposition.analyze(
            new String[]{"tank","mage","marksman","",""},
            new String[]{"tank","fighter","mage","",""});
        assertTrue(x.text.contains("部分英雄待確認"));
    }
    @Test public void malformedInputDoesNotCrash(){
        assertEquals("",TeamComposition.analyze(null,new String[5]).text);
        assertEquals("",TeamComposition.analyze(new String[3],new String[5]).text);
    }
}
