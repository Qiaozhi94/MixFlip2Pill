package io.github.qiaozhi94.mixflip2pill;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;

public class WhitelistTest {
    @Test
    public void containsEverythingOnlyWhileEnabled() {
        AtomicBoolean on = new AtomicBoolean(true);
        NotificationDirectOpen.Whitelist w = new NotificationDirectOpen.Whitelist(List.of("com.tencent.mm"), on::get);
        assertTrue(w.contains("com.example.any"));
        on.set(false);
        assertFalse(w.contains("com.example.any"));
        // 关掉开关后仍保留系统原有的白名单
        assertTrue(w.contains("com.tencent.mm"));
    }
}
