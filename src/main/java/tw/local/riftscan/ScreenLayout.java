package tw.local.riftscan;

/** Map a landscape game surface to the coordinate space used by the OCR templates. */
final class ScreenLayout {
    static final int WIDTH = 900, HEIGHT = 409;
    final int width, height, canvasWidth, center, right;
    final double scale;

    ScreenLayout(int w, int h) {
        if (!supported(w,h)) throw new IllegalArgumentException("Unsupported game surface");
        width=w;
        height=h;
        // The scoreboard spans x=86..814. Fit it inside narrower displays.
        scale=Math.min(h/(double)HEIGHT, w/728.0);
        canvasWidth=(int)Math.round(w/scale);
        center=(canvasWidth-WIDTH)/2;
        right=canvasWidth-WIDTH;
    }
    static boolean supported(int w,int h) {
        return h>=360 && w>=640 && (long)w*3>=4L*h && (long)w<=3L*h;
    }
    boolean nativeLayout() { return Math.abs(width/(double)height-WIDTH/(double)HEIGHT)<.004; }
    int outWidth() { return (int)Math.round(height*2.2); }
    int rightOffset() { return outWidth()-width; }
    double sourceX(int x,int anchor) { return (x+anchor)*scale; }
    double sourceY(int y,boolean centered) {
        return y*scale+(centered?(height-HEIGHT*scale)/2:0);
    }
}


