package tw.local.riftscan;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class MapAlertsResetTest {
    @Test public void identicalFrameRecoversAfterExplicitReset() {
        assertIdenticalFramesRecover(true);
    }

    @Test public void identicalFrameRecoversAfterCaptureGap() {
        assertIdenticalFramesRecover(false);
    }

    @Test public void reusedInputBufferDoesNotHideChangedPixels(){
        MapAlerts alerts = new MapAlerts();
        int[] pixels = new int[MapAlerts.W * MapAlerts.H];
        alerts.update(pixels, 10000);
        assertTrue(alerts.cacheRed.isEmpty());

        drawMarker(pixels, 61, 81, 0xffff0000);
        alerts.update(pixels, 11000);
        assertEquals(1, alerts.cacheRed.size());
        assertTrue(alerts.localFoes.isEmpty());

        alerts.update(pixels, 12000);
        assertEquals(1, alerts.localFoes.size());

        java.util.Arrays.fill(pixels, 0);
        alerts.update(pixels, 13000);
        assertTrue(alerts.localFoes.isEmpty());
    }

    @Test public void outlineShortcutPreservesTheMinimumDetectableRing(){
        MapAlerts alerts = new MapAlerts();
        int[] pixels = new int[MapAlerts.W * MapAlerts.H];
        drawMarker(pixels, 61, 81, 0xffff0000);
        // Leave 19 hits while preserving the eight angles used by the precheck.
        for (int angle : new int[]{1, 2, 4, 5, 7}) {
            pixels[markerPixel(61, 81, angle)] = 0;
        }
        assertEquals(1, alerts.detect(pixels).size());
        pixels[markerPixel(61, 81, 8)] = 0;
        assertTrue(alerts.detect(pixels).isEmpty());
    }

    @Test public void replaysCapturedMinimapAcrossAReset() throws Exception {
        byte[] rgb;
        try (java.io.InputStream fixture = getClass().getResourceAsStream("/map_base.rgb")) {
            org.junit.Assert.assertNotNull(fixture);
            rgb = fixture.readAllBytes();
        }
        int[] pixels = new int[MapAlerts.W * MapAlerts.H];
        assertEquals(pixels.length * 3, rgb.length);
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = 0xff000000 | (rgb[3*i] & 255) << 16
                | (rgb[3*i+1] & 255) << 8 | (rgb[3*i+2] & 255);
        }

        MapAlerts alerts = new MapAlerts();
        alerts.update(pixels, 10000);
        alerts.update(pixels, 11000);
        int foes = alerts.localFoes.size(), friends = alerts.localFriends.size();
        assertTrue(foes + friends > 0);

        alerts.reset();
        alerts.update(pixels, 12000);
        assertFalse(alerts.reusedDetections);
        assertTrue(alerts.localFoes.isEmpty());
        assertTrue(alerts.localFriends.isEmpty());
        alerts.update(pixels, 13000);
        assertTrue(alerts.reusedDetections);
        assertEquals(foes, alerts.localFoes.size());
        assertEquals(friends, alerts.localFriends.size());
    }

    private static void assertIdenticalFramesRecover(boolean explicitReset) {
        MapAlerts alerts = new MapAlerts();
        int[] pixels = new int[MapAlerts.W * MapAlerts.H];
        drawMarker(pixels, 61, 81, 0xffff0000);
        drawMarker(pixels, 141, 161, 0xff0080ff);

        alerts.update(pixels, 10000);
        alerts.update(pixels, 11000);
        assertEquals(1, alerts.localFoes.size());
        assertEquals(1, alerts.localFriends.size());

        int[] cachedPixels = alerts.cache;
        Object previousRed = alerts.cacheRed;
        Object previousBlue = alerts.cacheBlue;
        long resumedAt = 15000;
        if (explicitReset) {
            alerts.reset();
            assertTrue(alerts.localFoes.isEmpty());
            assertTrue(alerts.localFriends.isEmpty());
            resumedAt = 12000;
        }
        // The screenshot is unchanged, but confirmation requires two fresh frames.
        alerts.update(pixels, resumedAt);
        assertFalse(alerts.reusedDetections);
        assertSame(cachedPixels, alerts.cache);
        assertNotSame(previousRed, alerts.cacheRed);
        assertNotSame(previousBlue, alerts.cacheBlue);
        assertEquals(1, alerts.cacheRed.size());
        assertEquals(1, alerts.cacheBlue.size());
        assertTrue(alerts.localFoes.isEmpty());
        assertTrue(alerts.localFriends.isEmpty());

        alerts.update(pixels, resumedAt + 1000);
        assertTrue(alerts.reusedDetections);
        assertSame(alerts.cacheRed, alerts.localFoes);
        assertSame(alerts.cacheBlue, alerts.localFriends);
        assertEquals(1, alerts.localFoes.size());
        assertEquals(1, alerts.localFriends.size());
    }

    private static void drawMarker(int[] pixels, int centerX, int centerY, int color) {
        for (int angle = 0; angle < MapAlerts.ANGLES; angle++) {
            pixels[markerPixel(centerX, centerY, angle)] = color;
        }
    }

    private static int markerPixel(int centerX, int centerY, int angle) {
        double radians = angle * 2 * Math.PI / MapAlerts.ANGLES;
        int x = centerX + (int) Math.round(13 * Math.cos(radians));
        int y = centerY + (int) Math.round(13 * Math.sin(radians));
        return y * MapAlerts.W + x;
    }
}
