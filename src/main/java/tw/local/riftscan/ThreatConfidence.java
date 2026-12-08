package tw.local.riftscan;

/** Separates detection evidence from severity; no hidden-information claims. */
final class ThreatConfidence {
    static int fromMark(int ringScore,boolean confirmedInTwoFrames,boolean validMotion) {
        int points=Math.max(0,Math.min(40,ringScore));
        if(confirmedInTwoFrames)points+=35;
        if(validMotion)points+=25;
        return Math.min(100,points);
    }
    static boolean maySpeak(int dangerLevel,int confidence) {
        return dangerLevel>=3 && confidence>=65;
    }
}
