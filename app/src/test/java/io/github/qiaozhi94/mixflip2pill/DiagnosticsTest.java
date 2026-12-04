package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class DiagnosticsTest {
    @Test
    public void pinnedAppsAreCountedNotListed() {
        Map<String, Object> prefs = new LinkedHashMap<>();
        prefs.put(Features.PINNED_APPS, "com.tencent.mm,com.taobao.taobao");
        prefs.put(Features.PULL_DOWN_ZONES, true);
        String r = Diagnostics.report(Map.of("机型", "bixi"), List.of("com.android.systemui"),
                List.of("com.android.systemui", "system"), prefs);
        assertFalse(r.contains("com.tencent.mm"));
        assertTrue(r.contains("2 项"));
        assertTrue(r.contains(Features.PULL_DOWN_ZONES + " = true"));
        assertTrue(r.contains("缺少核心作用域: system"));
    }

    @Test
    public void emptyPinnedListIsZero() {
        assertEquals("（0 项，已省略）", Diagnostics.redact(Features.PINNED_APPS, ""));
    }
}
