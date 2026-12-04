package io.github.qiaozhi94.mixflip2pill;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/**
 * 隐藏外屏桌面图标下方的应用名称（外屏桌面 com.miui.fliphome 进程）。
 *
 * <p>桌面图标是 {@code LauncherAppItem}，名称在它的 {@code mAppTitle}。绑定或加载完成后按开关设为不可见；
 * 用 INVISIBLE 而不是 GONE，图标位置和格子大小不变。开关变化时刷新已显示的图标。
 */
final class DesktopLabels {
    private static final String TAG = "MF2P.Labels";
    private static final String ITEM = "com.miui.fliphome.view.LauncherAppItem";

    private final BooleanSupplier hide;
    private final Handler main = new Handler(Looper.getMainLooper());
    /** 图标 → 名称是不是我们藏的（关掉开关时只恢复这些，桌面自己藏的不动）。 */
    private final Map<View, Boolean> items = Collections.synchronizedMap(new WeakHashMap<>());
    private Field title;

    private DesktopLabels(BooleanSupplier hide) {
        this.hide = hide;
    }

    static DesktopLabels install(XposedInterface x, ClassLoader cl, BooleanSupplier hide) {
        DesktopLabels labels = new DesktopLabels(hide);
        try {
            Class<?> c = cl.loadClass(ITEM);
            labels.title = c.getDeclaredField("mAppTitle");
            labels.title.setAccessible(true);
            for (Method m : new Method[]{c.getDeclaredMethod("onFinishInflate"),
                    c.getDeclaredMethod("bindItem", cl.loadClass("com.miui.fliphome.shortcut.ShortcutInfo"))}) {
                x.hook(m).intercept(chain -> {
                    Object r = chain.proceed();
                    if (chain.getThisObject() instanceof View v) labels.apply(v);
                    return r;
                });
            }
            Log.i(TAG, "desktop labels hook installed");
            return labels;
        } catch (Throwable t) {
            Log.e(TAG, "desktop labels hook failed", t);
            return null;
        }
    }

    void refreshAll() {
        main.post(() -> {
            List<View> list;
            synchronized (items) {
                list = new ArrayList<>(items.keySet());
            }
            for (View v : list) apply(v);
        });
    }

    private void apply(View item) {
        try {
            if (!(title.get(item) instanceof View t)) return;
            if (hide.getAsBoolean()) {
                if (t.getVisibility() == View.VISIBLE) {
                    t.setVisibility(View.INVISIBLE);
                    items.put(item, Boolean.TRUE);
                } else {
                    items.putIfAbsent(item, Boolean.FALSE);
                }
            } else if (Boolean.TRUE.equals(items.put(item, Boolean.FALSE))) {
                t.setVisibility(View.VISIBLE);
            }
        } catch (Throwable t) {
            Log.e(TAG, "apply label visibility failed", t);
        }
    }
}
