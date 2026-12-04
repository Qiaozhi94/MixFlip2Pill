package io.github.qiaozhi94.mixflip2pill;

import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * 倒置握持时让外屏顶边下拉的分区和正握一致：左 1/3 通知栏、右 2/3 控制中心。
 *
 * <p>系统界面 {@code ControlCenterEventHandlerImpl.calculateCtrlHotZone(start, width, rtl)} 把去掉镜头列后的
 * 内容区（start 起、宽 width）右半边当作控制中心热区；镜头列在右（正握）时调用方再把热区右端补到屏幕边，
 * 结果约为 405–1208。倒置时镜头列在左（start = 398），没有这一步补偿，热区只剩 803–1208。
 * 这里在倒置时按「镜头列在右」重算：热区 = 内容区宽度的右半边起点 .. 屏幕右边。
 */
final class InvertedPullSplit {
    private static final String TAG = "MF2P.Pull";
    private static final String HANDLER = "com.miui.systemui.controlcenter.container.ControlCenterEventHandlerImpl";

    private InvertedPullSplit() {}

    static void install(XposedInterface x, ClassLoader cl, BooleanSupplier enabled) {
        try {
            Method m = cl.loadClass(HANDLER).getDeclaredMethod("calculateCtrlHotZone",
                    float.class, float.class, boolean.class);
            x.hook(m).intercept(chain -> {
                float start = (Float) chain.getArg(0);
                float width = (Float) chain.getArg(1);
                boolean rtl = (Boolean) chain.getArg(2);
                // 只处理外屏倒置：镜头列在左、内容区一直伸到屏幕右边
                if (!enabled.getAsBoolean() || rtl || start <= 0f
                        || Math.round(start + width) != CoverGeometry.WIDTH) {
                    return chain.proceed();
                }
                // 按镜头列在右算出 (宽度右半起点, 宽度)，再把右端换成屏幕右边
                Object asIfRight = chain.proceed(new Object[]{0f, width, false});
                Object lo = asIfRight.getClass().getMethod("getFirst").invoke(asIfRight);
                Verbose.log(TAG, "inverted pull split: control center from x " + lo + " to " + (start + width));
                return asIfRight.getClass().getConstructor(Object.class, Object.class)
                        .newInstance(lo, start + width);
            });
            Log.i(TAG, "inverted pull split hook installed");
        } catch (Throwable t) {
            Log.e(TAG, "inverted pull split hook failed", t);
        }
    }
}
