package io.github.qiaozhi94.mixflip2pill;

import android.content.Context;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * 外屏上不让输入法再为镜头列让一次位（system_server）。
 *
 * <p>{@link CoverImeArea} 已把输入法窗口限制在镜头左侧 0..810。但谷歌键盘还会读 {@code Display.getCutout()}：
 * 外屏的挖孔声明为右侧安全区 398 px（镜头列，屏幕坐标），键盘在 810 宽的窗口里再让出 398，只剩 412 px，
 * 按键挤在左半边（2026-12-04 从谷歌键盘自己的 dump 确认：rightCutout=398、keyboardWidthDefault=412）。
 *
 * <p>倒置时同理：镜头列转到左上、在键盘区域上方，谷歌键盘仍按左侧安全区 398 让位，按键只占 404..1208。
 *
 * <p>这里在显示服务把 {@code DisplayInfo} 交给默认输入法进程时，若外屏正握（ROTATION_0，「正握时避开右下镜头」开）
 * 或倒置（ROTATION_180，「倒置时铺满镜头下方」开），返回去掉挖孔的副本。只改这一个调用方，不影响其他应用。
 */
final class ImeCutoutStrip {
    private static final String TAG = "MF2P.Ime";
    private static final int ROTATION_0 = 0;
    private static final int ROTATION_180 = 2;

    private final XposedInterface x;
    private final BooleanSupplier avoidLens;
    private final BooleanSupplier fillBand;

    private Constructor<?> copy;
    private Field displayCutout;
    private Field logicalWidth;
    private Field logicalHeight;
    private Field rotation;

    /** 默认输入法包名 → appId 的缓存（getDisplayInfo 调用很频繁）。 */
    private volatile String cachedPkg = "";
    private volatile int cachedAppId = -1;
    private volatile boolean reportedFailure;
    private volatile int lastLoggedUid = -1;

    ImeCutoutStrip(XposedInterface x, BooleanSupplier avoidLens, BooleanSupplier fillBand) {
        this.x = x;
        this.avoidLens = avoidLens;
        this.fillBand = fillBand;
    }

    void install(ClassLoader cl) throws ReflectiveOperationException {
        Class<?> info = Class.forName("android.view.DisplayInfo");
        copy = info.getDeclaredConstructor(info);
        displayCutout = info.getDeclaredField("displayCutout");
        logicalWidth = info.getDeclaredField("logicalWidth");
        logicalHeight = info.getDeclaredField("logicalHeight");
        rotation = info.getDeclaredField("rotation");
        for (Field f : new Field[]{displayCutout, logicalWidth, logicalHeight, rotation}) f.setAccessible(true);

        Class<?> dms = cl.loadClass("com.android.server.display.DisplayManagerService");
        Method m = dms.getDeclaredMethod("getDisplayInfoInternal", int.class, int.class);
        x.hook(m).intercept(chain -> {
            Object r = chain.proceed();
            if (r == null || (int) chain.getArg(0) != 0) return r;
            try {
                if (!keyboardAvoidsLens(r) || displayCutout.get(r) == null) return r;
                int uid = (int) chain.getArg(1);
                long token = android.os.Binder.clearCallingIdentity();
                boolean ime;
                try {
                    ime = isImeUid(uid);
                } finally {
                    android.os.Binder.restoreCallingIdentity(token);
                }
                if (!ime) return r;
                Object out = copy.newInstance(r);
                displayCutout.set(out, null);
                // 调用很频繁，只在换了输入法进程时记一行
                if (uid != lastLoggedUid) {
                    lastLoggedUid = uid;
                    Verbose.log(TAG, "display info without cutout for ime uid " + uid);
                }
                return out;
            } catch (Throwable t) {
                reportOnce(t);
                return r;
            }
        });
        x.log(Log.INFO, TAG, "ime cutout strip hook installed");
    }

    /** 显示 0 是外屏竖向，且这个方向上 {@link CoverImeArea} 已经把键盘放在镜头列之外。 */
    private boolean keyboardAvoidsLens(Object info) throws IllegalAccessException {
        if (logicalWidth.getInt(info) != CoverGeometry.WIDTH || logicalHeight.getInt(info) != CoverGeometry.HEIGHT) {
            return false;
        }
        int r = rotation.getInt(info);
        return (r == ROTATION_0 && avoidLens.getAsBoolean()) || (r == ROTATION_180 && fillBand.getAsBoolean());
    }

    private boolean isImeUid(int uid) {
        String pkg = CoverImeArea.defaultImePackage();
        if (pkg.isEmpty()) return false;
        if (!pkg.equals(cachedPkg)) {
            cachedAppId = appIdOf(pkg);
            cachedPkg = pkg;
        }
        return cachedAppId >= 0 && uid % 100000 == cachedAppId;
    }

    private static int appIdOf(String pkg) {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            Context ctx = (Context) at.getMethod("getSystemContext").invoke(thread);
            return ctx.getPackageManager().getApplicationInfo(pkg, 0).uid % 100000;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 跑在显示服务的核心路径上：出错只记一次日志，保持原数据。 */
    private void reportOnce(Throwable t) {
        if (reportedFailure) return;
        reportedFailure = true;
        x.log(Log.ERROR, TAG, "ime cutout strip failed, leaving display info untouched", t);
    }
}
