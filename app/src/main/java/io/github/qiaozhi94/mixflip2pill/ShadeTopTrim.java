package io.github.qiaozhi94.mixflip2pill;

import android.content.Context;
import android.util.DisplayMetrics;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * 去掉外屏通知栏、控制中心顶部的留白。
 *
 * <p>两者共用一个顶栏，高度来自 {@code ShadeHeaderControllerImpl.getCombinedHeaderHeight()}；外屏上取
 * 「外屏顶栏尺寸」与状态栏高度中较大的一个，顶部留出了状态栏那一条。外屏应用全屏后状态栏本来就看不见，
 * 这里把这个高度减掉 {@link #TRIM_PX}（不低于 {@link #MIN_HEIGHT_PX}），列表和控制中心跟着上移。
 * 系统界面里十几处布局都从这一个方法取高度，改这一处它们保持一致。
 */
final class ShadeTopTrim {
    private static final String TAG = "MF2P.Shade";
    private static final String CONTROLLER = "com.miui.systemui.shade.header.ShadeHeaderControllerImpl";
    /** 外屏状态栏那一条的高度（docs/design.md「顶部留白 y 0–65」）。 */
    static final int TRIM_PX = 65;
    /** 顶栏最少保留的高度，放得下时间和日期。 */
    static final int MIN_HEIGHT_PX = 168;
    /** 调试用：setprop debug.mf2p.shade_trim <px> 在线改减掉的高度，下次展开生效。 */
    private static final String TRIM_PROP = "debug.mf2p.shade_trim";

    private static volatile float lastLogged = -1f;

    private ShadeTopTrim() {}

    static void install(XposedInterface x, ClassLoader cl, BooleanSupplier enabled) {
        try {
            Class<?> c = cl.loadClass(CONTROLLER);
            Method m = c.getDeclaredMethod("getCombinedHeaderHeight");
            Field contextField = c.getDeclaredField("context");
            contextField.setAccessible(true);
            x.hook(m).intercept(chain -> {
                float height = (Float) chain.proceed();
                if (!enabled.getAsBoolean()) return height;
                Context ctx = (Context) contextField.get(chain.getThisObject());
                if (!isCover(ctx)) return height;
                float out = trimmed(height, trimPx());
                // 调用很频繁，只在结果变化时记一行
                if (out != lastLogged) {
                    lastLogged = out;
                    Verbose.log(TAG, "shade header " + height + " -> " + out);
                }
                return out;
            });
            Log.i(TAG, "shade top trim hook installed");
        } catch (Throwable t) {
            Log.e(TAG, "shade top trim hook failed", t);
        }
    }

    /** 减掉 trim，但不低于 {@link #MIN_HEIGHT_PX}；本来就不高于下限的不动。 */
    static float trimmed(float height, int trim) {
        if (height <= MIN_HEIGHT_PX) return height;
        return Math.max(MIN_HEIGHT_PX, height - trim);
    }

    private static int trimPx() {
        try {
            Object v = Class.forName("android.os.SystemProperties").getMethod("getInt", String.class, int.class)
                    .invoke(null, TRIM_PROP, TRIM_PX);
            return (Integer) v;
        } catch (Throwable t) {
            return TRIM_PX;
        }
    }

    /** 当前顶栏所在的是外屏（1208 × 1392，横竖任一方向）。 */
    private static boolean isCover(Context ctx) {
        if (ctx == null) return false;
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int lo = Math.min(dm.widthPixels, dm.heightPixels);
        int hi = Math.max(dm.widthPixels, dm.heightPixels);
        return lo == CoverGeometry.WIDTH && hi == CoverGeometry.HEIGHT;
    }
}
