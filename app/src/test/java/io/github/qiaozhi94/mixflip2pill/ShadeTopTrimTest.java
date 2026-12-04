package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ShadeTopTrimTest {
    @Test
    public void trimsTallHeader() {
        assertEquals(235f - 65f, ShadeTopTrim.trimmed(235f, 65), 0f);
    }

    @Test
    public void neverGoesBelowMinimum() {
        assertEquals(ShadeTopTrim.MIN_HEIGHT_PX, ShadeTopTrim.trimmed(200f, 65), 0f);
    }

    @Test
    public void leavesShortHeaderAlone() {
        assertEquals(120f, ShadeTopTrim.trimmed(120f, 65), 0f);
    }
}
