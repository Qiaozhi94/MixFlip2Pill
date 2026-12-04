package io.github.qiaozhi94.mixflip2pill;

import android.content.res.Configuration;
import android.graphics.Rect;
import android.util.Log;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/**
 * 外屏输入法区域（system_server）：改写输入法容器 {@code ImeContainer} 解析出的配置。
 *
 * <p>输入法进程的配置跟随这个容器（WindowProcessController 注册在它上面），输入法窗口也按它的边界排版，
 * 所以只改容器就能让键盘按新的宽高重新排版，而不是被裁掉：
 * <ul>
 *   <li>正握（ROTATION_0，镜头在右下 x 810–1208）：边界 0..810 × 全高，340 dpi（约 381 dp 宽，手机布局）。</li>
 *   <li>倒置（ROTATION_180，镜头在左上 y 0–728）：键盘铺满镜头下方 1208 × 664 的横向区域，顶边贴镜头下沿
 *       （区域顶边见 {@link #BAND_AREA_TOP}），380 dpi，按竖屏排版。</li>
 * </ul>
 * 只在父配置是外屏尺寸时生效；展开后父配置变成内屏，下次解析时自动恢复。
 *
 * <p>小米 ProcessCompat 会给输入法进程另行下发「固定宽高比」配置（外屏原始的 1208 宽、520 dpi），
 * 和窗口的配置对不上，谷歌键盘就按错误的宽度排版（按键挤在左半边）。所以输入法进程下发配置
 * （{@code WindowProcessController.dispatchConfiguration} / {@code getWindowProcessControllerConfig}）时
 * 也补上同样的区域与密度。
 *
 * <p>根源上还让 ProcessCompat 不给当前默认输入法的进程套固定宽高比：Hook
 * {@code ActivityTaskManagerServiceImpl.shouldNotApplyAspectRatio(String)}，包名是默认输入法时返回 true。
 * 只靠下发时补丁，框架重启后偶尔会被 ProcessCompat 的下发覆盖回 1208 宽。
 *
 * <p>另外，谷歌键盘进程跟的是外屏整体配置，而不是输入法容器；合上时系统先给它下发了配置、之后才解析输入法容器，
 * 那次下发时区域还没记下，就漏改了，之后配置不再变化也不会再下发。所以区域一变就在后台线程拿全局锁，
 * 主动给所有输入法进程重发一次当前配置（经上面的补丁改写）。
 */
final class CoverImeArea {
    private static final String TAG = "MF2P.Ime";
    static final int PORTRAIT_WIDTH = 810;
    static final int PORTRAIT_DPI = 340;
    /** 镜头下沿：键盘顶边应贴在这里。 */
    static final int BAND_TOP = 728;
    /**
     * 输入法区域实际的顶边。谷歌键盘的高度按可用高度的比例算（实测竖屏排版约 75%、与密度基本无关），
     * 区域若只给镜头下方的 664 px，键盘只有约 470 px 高。2026-11-30 实测谷歌键盘（默认键盘高度）：
     * 区域顶边 502 → 键盘顶边 732，贴住镜头下沿 728。区域里键盘上方的部分是透明的，不接收触摸。
     */
    static final int BAND_AREA_TOP = 502;
    static final int BAND_DPI = 380;
    /** 调试用：{@code setprop debug.mf2p.ime_band "<dpi>[,p|l[,<区域顶边 px>]]"} 覆盖倒置时的参数，下次转屏生效。 */
    private static final String BAND_TUNING_PROP = "debug.mf2p.ime_band";

    private final XposedInterface x;
    private final BooleanSupplier avoidLens;
    private final BooleanSupplier fillBand;
    /** 设置页的键盘微调（见 {@link Features#IME_PORTRAIT_DPI} 等），下次转屏或开合时生效。 */
    private final IntSupplier portraitDpi;
    private final IntSupplier bandDpi;
    private final IntSupplier bandAreaTop;

    private Class<?> imeContainer;
    private Field windowConfiguration;
    private Method getBounds;
    private Method getRotation;
    private Method setBounds;
    private Method setAppBounds;
    private Method setMaxBounds;
    private Method getResolved;
    private volatile boolean reportedFailure;
    private Method getDisplayContent;
    private Method getDisplayId;
    private java.lang.reflect.Field hasImeService;
    private java.lang.reflect.Field wmServiceField;
    private java.lang.reflect.Field atmServiceField;
    private java.lang.reflect.Field processMapField;
    private java.lang.reflect.Field globalLockField;
    private Method getPidMap;
    private Method containerConfiguration;
    private Method dispatchConfiguration;
    private android.os.Handler pusher;

    /** 显示 0 上当前生效的输入法区域；null 表示没有改写（展开、开关关闭或横屏）。 */
    private volatile Rect activeArea;
    private volatile int activeDpi;
    private volatile int activeOrientation;

    CoverImeArea(XposedInterface x, BooleanSupplier avoidLens, BooleanSupplier fillBand,
                 IntSupplier portraitDpi, IntSupplier bandDpi, IntSupplier bandAreaTop) {
        this.portraitDpi = portraitDpi;
        this.bandDpi = bandDpi;
        this.bandAreaTop = bandAreaTop;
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
        Class<?> wcClass = cl.loadClass("com.android.server.wm.WindowContainer");
        getDisplayContent = wcClass.getDeclaredMethod("getDisplayContent");
        getDisplayContent.setAccessible(true);
        getDisplayId = cl.loadClass("com.android.server.wm.DisplayContent").getDeclaredMethod("getDisplayId");
        getDisplayId.setAccessible(true);
        Class<?> wpc = cl.loadClass("com.android.server.wm.WindowProcessController");
        hasImeService = wpc.getDeclaredField("mHasImeService");
        hasImeService.setAccessible(true);
        wmServiceField = wcClass.getDeclaredField("mWmService");
        wmServiceField.setAccessible(true);
        atmServiceField = cl.loadClass("com.android.server.wm.WindowManagerService").getDeclaredField("mAtmService");
        atmServiceField.setAccessible(true);
        Class<?> atmsClass = cl.loadClass("com.android.server.wm.ActivityTaskManagerService");
        processMapField = atmsClass.getDeclaredField("mProcessMap");
        processMapField.setAccessible(true);
        globalLockField = atmsClass.getDeclaredField("mGlobalLock");
        globalLockField.setAccessible(true);
        getPidMap = cl.loadClass("com.android.server.wm.WindowProcessControllerMap").getDeclaredMethod("getPidMap");
        getPidMap.setAccessible(true);
        containerConfiguration = cc.getDeclaredMethod("getConfiguration");
        containerConfiguration.setAccessible(true);
        dispatchConfiguration = wpc.getDeclaredMethod("dispatchConfiguration", Configuration.class);
        dispatchConfiguration.setAccessible(true);
        android.os.HandlerThread pushThread = new android.os.HandlerThread("MF2P-ime");
        pushThread.start();
        pusher = new android.os.Handler(pushThread.getLooper());

        x.hook(displayArea.getDeclaredMethod("resolveOverrideConfiguration", Configuration.class)).intercept(chain -> {
            Object r = chain.proceed();
            Object self = chain.getThisObject();
            if (imeContainer.isInstance(self)) {
                try {
                    Object dc = getDisplayContent.invoke(self);
                    boolean primary = dc != null && (int) getDisplayId.invoke(dc) == 0;
                    Configuration resolved = (Configuration) getResolved.invoke(self);
                    Rect applied = adjust(resolved, (Configuration) chain.getArg(0));
                    if (primary) {
                        Rect before = activeArea;
                        if (applied != null) {
                            activeDpi = resolved.densityDpi;
                            activeOrientation = resolved.orientation;
                        }
                        activeArea = applied;
                        if (!java.util.Objects.equals(before, applied)) {
                            Object container = self;
                            pusher.post(() -> pushToImeProcesses(container));
                        }
                    }
                } catch (Throwable t) {
                    if (!reportedFailure) {
                        reportedFailure = true;
                        x.log(Log.ERROR, TAG, "ime area override failed", t);
                    }
                }
            }
            return r;
        });
        // 输入法进程的配置：补上与容器一致的区域和密度
        x.hook(wpc.getDeclaredMethod("dispatchConfiguration", Configuration.class)).intercept(chain -> {
            Configuration patched = patchForIme(chain.getThisObject(), (Configuration) chain.getArg(0));
            return patched == null ? chain.proceed() : chain.proceed(new Object[]{patched});
        });
        x.hook(wpc.getDeclaredMethod("getWindowProcessControllerConfig")).intercept(chain -> {
            Object r = chain.proceed();
            Configuration patched = r instanceof Configuration c ? patchForIme(chain.getThisObject(), c) : null;
            return patched == null ? r : patched;
        });
        // 输入法进程后启动时（区域早已记下，之后配置不再变化），在输入法窗口挂上时也重发一次
        try {
            Class<?> dcClass = cl.loadClass("com.android.server.wm.DisplayContent");
            Method getImeContainer = dcClass.getDeclaredMethod("getImeContainer");
            getImeContainer.setAccessible(true);
            x.hook(dcClass.getDeclaredMethod("setImeWindow", cl.loadClass("com.android.server.wm.WindowState")))
                    .intercept(chain -> {
                        Object r = chain.proceed();
                        try {
                            Object dc = chain.getThisObject();
                            if (activeArea != null && chain.getArg(0) != null && (int) getDisplayId.invoke(dc) == 0) {
                                Object container = getImeContainer.invoke(dc);
                                pusher.post(() -> pushToImeProcesses(container));
                            }
                        } catch (Throwable ignored) {
                            // 只是补发，失败时维持原状
                        }
                        return r;
                    });
        } catch (Throwable t) {
            x.log(Log.WARN, TAG, "ime window hook failed", t);
        }
        try {
            Class<?> atmsImpl = cl.loadClass("com.android.server.wm.ActivityTaskManagerServiceImpl");
            x.hook(atmsImpl.getDeclaredMethod("shouldNotApplyAspectRatio", String.class)).intercept(chain -> {
                Object pkg = chain.getArg(0);
                if ((avoidLens.getAsBoolean() || fillBand.getAsBoolean()) && pkg instanceof String p && p.equals(defaultImePackage())) {
                    return Boolean.TRUE;
                }
                return chain.proceed();
            });
        } catch (Throwable t) {
            x.log(Log.WARN, TAG, "ProcessCompat exemption for IME failed", t);
        }
        x.log(Log.INFO, TAG, "cover ime area hook installed");
    }

    private static String systemProperty(String key) {
        try {
            Object v = Class.forName("android.os.SystemProperties").getMethod("get", String.class, String.class)
                    .invoke(null, key, "");
            return v == null ? "" : (String) v;
        } catch (Throwable t) {
            return "";
        }
    }

    /** 在全局锁内给所有输入法进程重发当前配置；dispatchConfiguration 的 Hook 会补上区域。 */
    private void pushToImeProcesses(Object container) {
        try {
            Object atms = atmServiceField.get(wmServiceField.get(container));
            Object lock = globalLockField.get(atms);
            int pushed = 0;
            synchronized (lock) {
                android.util.SparseArray<?> map = (android.util.SparseArray<?>) getPidMap.invoke(processMapField.get(atms));
                for (int i = 0; i < map.size(); i++) {
                    Object wpc = map.valueAt(i);
                    if (wpc == null || !hasImeService.getBoolean(wpc)) continue;
                    Configuration current = new Configuration((Configuration) containerConfiguration.invoke(wpc));
                    dispatchConfiguration.invoke(wpc, current);
                    pushed++;
                }
            }
            x.log(Log.INFO, TAG, "ime area " + activeArea + " pushed to " + pushed + " ime process(es)");
        } catch (Throwable t) {
            x.log(Log.ERROR, TAG, "push ime config failed", t);
        }
    }

    /** 当前默认输入法的包名；取不到时返回空串。 */
    static String defaultImePackage() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            android.content.Context ctx = (android.content.Context) at.getMethod("getSystemContext").invoke(thread);
            String id = android.provider.Settings.Secure.getString(ctx.getContentResolver(),
                    android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
            android.content.ComponentName cn = id == null ? null : android.content.ComponentName.unflattenFromString(id);
            return cn == null ? "" : cn.getPackageName();
        } catch (Throwable t) {
            return "";
        }
    }

    /** 输入法进程的配置副本，补上当前区域；不需要改时返回 null。 */
    private Configuration patchForIme(Object wpc, Configuration config) {
        Rect area = activeArea;
        if (area == null || config == null) return null;
        try {
            if (!hasImeService.getBoolean(wpc)) return null;
            Configuration copy = new Configuration(config);
            apply(copy, area, activeDpi);
            copy.orientation = activeOrientation;
            return copy;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 改写容器配置；返回生效的区域，没改写时返回 null。 */
    private Rect adjust(Configuration resolved, Configuration parent) throws ReflectiveOperationException {
        Object parentWc = windowConfiguration.get(parent);
        Rect pb = (Rect) getBounds.invoke(parentWc);
        boolean cover = (pb.width() == CoverGeometry.WIDTH && pb.height() == CoverGeometry.HEIGHT);
        if (!cover) return null;  // 只处理外屏竖向（ROTATION_0 / 180）；横屏系统本身不弹键盘
        int rotation = (int) getRotation.invoke(parentWc);
        Rect area;
        int dpi;
        if (rotation == 0 && avoidLens.getAsBoolean()) {
            area = new Rect(0, 0, PORTRAIT_WIDTH, CoverGeometry.HEIGHT);
            dpi = portraitDpi.getAsInt();
        } else if (rotation == 2 && fillBand.getAsBoolean()) {
            area = new Rect(0, bandAreaTop.getAsInt(), CoverGeometry.WIDTH, CoverGeometry.HEIGHT);
            dpi = bandDpi.getAsInt();
            String tuning = systemProperty(BAND_TUNING_PROP);
            // 横向排版时谷歌键盘被压扁；按竖屏排版，键盘比例正常
            Integer orientation = Configuration.ORIENTATION_PORTRAIT;
            if (!tuning.isEmpty()) {
                String[] parts = tuning.split(",");
                try {
                    dpi = Integer.parseInt(parts[0].trim());
                } catch (NumberFormatException ignored) {
                    // 保留默认密度
                }
                if (parts.length > 1 && !parts[1].trim().isEmpty()) {
                    orientation = parts[1].trim().startsWith("p")
                            ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE;
                }
                if (parts.length > 2) {
                    try {
                        area.top = Integer.parseInt(parts[2].trim());
                    } catch (NumberFormatException ignored) {
                        // 保留默认顶边
                    }
                }
            }
            apply(resolved, area, dpi);
            if (orientation != null) resolved.orientation = orientation;
            return area;
        } else {
            return null;
        }
        apply(resolved, area, dpi);
        return area;
    }

    private void apply(Configuration resolved, Rect area, int dpi) throws ReflectiveOperationException {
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
