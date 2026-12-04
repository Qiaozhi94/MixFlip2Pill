package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class PinnedAppsCardTest {
    @Test
    public void parsesInOrderWithoutBlanksOrDuplicates() {
        assertEquals(List.of("a", "b", "c"), PinnedAppsCard.parse(" a,,b, a ,c"));
    }

    @Test
    public void keepsAtMostFour() {
        assertEquals(List.of("a", "b", "c", "d"), PinnedAppsCard.parse("a,b,c,d,e"));
    }

    @Test
    public void emptyOrNullIsEmpty() {
        assertEquals(List.of(), PinnedAppsCard.parse(""));
        assertEquals(List.of(), PinnedAppsCard.parse(null));
    }
}
