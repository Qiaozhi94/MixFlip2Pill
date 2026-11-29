package io.github.qiaozhi94.mixflip2pill;

import android.content.res.Configuration;
import android.graphics.Rect;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * 外屏输入法区域（system_server）：改写输入法容器 {@code ImeContainer} 解析出的配置。
 *
 * <p>输入法进程的配置跟随这个容器（WindowProcessController 注册在它上面），输入法窗口也按它的边界排版，
 * 所以只改容器就能让键盘按新的宽高重新排版，而不是被裁掉：
 * <ul>
 *   <li>正握（ROTATION_0，镜头在右下 x 810–1208）：边界 0..810 × 全高，340 dpi（约 381 dp 宽，手机布局）。</li>
 *   <li>倒置（ROTATION_180，镜头在左上 y 0–728）：边界为镜头下方 1208 × 664 的横向区域，380 dpi，横向布局。</li>
 * </ul>
 * 只在父配置是外屏尺寸时生效；展开后父配置变成内屏，下次解析时自动恢复。
 */
final class CoverImeArea {
    private static final String TAG = "MF2P.Ime";
    static final int PORTRAIT_WIDTH = 810;
    static final int PORTRAIT_DPI = 340;
    static final int BAND_TOP = 728;
    static final int BAND_DPI = 380;

    private final XposedInterface x;
    private final BooleanSupplier avoidLens;
    private final BooleanSupplier fillBand;

    private Class<?> imeContainer;
    private Field windowConfiguration;
    private Method getBounds;
    private Method getRotation;
    private Method setBounds;
    private Method setAppBounds;
    private Method setMaxBounds;
    private Method getResolved;
    private volatile boolean reportedFailure;

    CoverImeArea(XposedInterface x, BooleanSupplier avoidLens, BooleanSupplier fillBand) {
        this.x = x;
        this.avoidLens = avoidLens;
        this.fillBand = fillBand;
    }

    void install(ClassLoader cl) throws ReflectiveOperationException {
        imeContainer = cl.loadClass("com.android.server.wm.ImeContainer");
        Class<?> displayArea = cl.loadClass("com.android.server.wm.DisplayArea");
        Class<?> cc = cl.loadClass("com.android.server.wm.ConfigurationContainer");
        Class<?> wc = Class.forName("android.app.WindowConfiguration");
        windowConfiguration = Configuration.class.getField("windowConfiguration");
        getBounds = wc.getMethod("getBounds");
        getRotation = wc.getMethod("getRotation");
        setBounds = wc.getMethod("setBounds", Rect.class);
        setAppBounds = wc.getMethod("setAppBounds", Rect.class);
        setMaxBounds = wc.getMethod("setMaxBounds", Rect.class);
        getResolved = cc.getDeclaredMethod("getResolvedOverrideConfiguration");
        getResolved.setAccessible(true);

        x.hook(displayArea.getDeclaredMethod("resolveOverrideConfiguration", Configuration.class)).intercept(chain -> {
            Object r = chain.proceed();
            Object self = chain.getThisObject();
            if (imeContainer.isInstance(self)) {
                try {
                    adjust((Configuration) getResolved.invoke(self), (Configuration) chain.getArg(0));
                } catch (Throwable t) {
                    if (!reportedFailure) {
                        reportedFailure = true;
                        x.log(Log.ERROR, TAG, "ime area override failed", t);
                    }
                }
            }
            return r;
        });
        x.log(Log.INFO, TAG, "cover ime area hook installed");
    }

    private void adjust(Configuration resolved, Configuration parent) throws ReflectiveOperationException {
        Object parentWc = windowConfiguration.get(parent);
        Rect pb = (Rect) getBounds.invoke(parentWc);
        boolean cover = (pb.width() == CoverGeometry.WIDTH && pb.height() == CoverGeometry.HEIGHT);
        if (!cover) return;  // 只处理外屏竖向（ROTATION_0 / 180）；横屏系统本身不弹键盘
        int rotation = (int) getRotation.invoke(parentWc);
        Rect area;
        int dpi;
        if (rotation == 0 && avoidLens.getAsBoolean()) {
            area = new Rect(0, 0, PORTRAIT_WIDTH, CoverGeometry.HEIGHT);
            dpi = PORTRAIT_DPI;
        } else if (rotation == 2 && fillBand.getAsBoolean()) {
            area = new Rect(0, BAND_TOP, CoverGeometry.WIDTH, CoverGeometry.HEIGHT);
            dpi = BAND_DPI;
        } else {
            return;
        }
        Object wc = windowConfiguration.get(resolved);
        setBounds.invoke(wc, area);
        setAppBounds.invoke(wc, area);
        setMaxBounds.invoke(wc, area);
        resolved.densityDpi = dpi;
        resolved.screenWidthDp = Math.round(area.width() * 160f / dpi);
        resolved.screenHeightDp = Math.round(area.height() * 160f / dpi);
        resolved.smallestScreenWidthDp = Math.min(resolved.screenWidthDp, resolved.screenHeightDp);
        resolved.orientation = area.width() > area.height()
                ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
    }
}
