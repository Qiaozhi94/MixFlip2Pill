package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BackgroundSamplerTest {
    @Test
    public void averagesRelativeLuminanceAndSkipsTransparentPixels() {
        int white = 0xFFFFFFFF, black = 0xFF000000, transparent = 0x00FFFFFF;
        assertEquals(0.5f, BackgroundSampler.averageLuminance(new int[]{white, black, transparent}), 1e-4f);
        assertEquals(1f, BackgroundSampler.averageLuminance(new int[]{white}), 1e-4f);
        assertEquals(0f, BackgroundSampler.averageLuminance(new int[]{transparent}), 0f);
        // 纯绿比纯红亮得多（人眼对绿色更敏感）
        float green = BackgroundSampler.averageLuminance(new int[]{0xFF00FF00});
        float red = BackgroundSampler.averageLuminance(new int[]{0xFFFF0000});
        assertEquals(0.7152f, green, 1e-4f);
        assertEquals(0.2126f, red, 1e-4f);
    }
}
