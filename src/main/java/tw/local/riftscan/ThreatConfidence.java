package tw.local.riftscan;

/** Separates detection evidence from severity; no hidden-information claims. */
final class ThreatConfidence {
    static int fromMark(int ringScore,boolean confirmedInTwoFrames,boolean validMotion) {
        int points=Math.max(0,Math.min(40,ringScore));
        if(confirmedInTwoFrames)points+=35;
        if(validMotion)points+=25;
        return Math.min(100,points);
    }
    /** Assessment uses only visible minimap markers, not map fog or inferred enemy positions. */
    static final class Evidence {
        final int confidence, level;
        final boolean confirmed;
        Evidence(int confidence,int level,boolean confirmed){
            this.confidence=confidence;this.level=level;this.confirmed=confirmed;
        }
        String label(){
            String grade=level>=3?"高":level==2?"中":"低";
            String basis=confirmed?"連續畫面確認":confidence>=40?"單張畫面推估":"位置待確認";
            return "危險："+grade+"｜"+basis;
        }
    }
    /** Nearby threat proof from the same frame; fully separates alert severity and confidence. */
    static Evidence assess(int dangerLevel,MapAlerts.Mark me,
        java.util.List<MapAlerts.Mark> visible,java.util.List<MapAlerts.Mark> confirmed){
        int score=0;boolean stable=false;
        if(me!=null && visible!=null){
            for(MapAlerts.Mark m:visible){
                if(m.distance(me)>Focus.FAR*Focus.FAR)continue;
                boolean match=false;
                if(confirmed!=null)for(MapAlerts.Mark c:confirmed)
                    if(c.distance(m)<=12*12){match=true;break;}
                int rating=fromMark(m.score,match,false);
                if(rating>score){score=rating;stable=match;}
            }
        }
        return new Evidence(score,Math.max(1,Math.min(3,dangerLevel)),stable);
    }
    static boolean maySpeak(int dangerLevel,int confidence) {
        return dangerLevel>=3 && confidence>=65;
    }
}
