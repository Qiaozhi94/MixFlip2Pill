package io.github.qiaozhi94.mixflip2pill;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import android.view.WindowInsets;
import android.view.WindowManager;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/**
 * 外屏应用全屏 + 顶栏去留白（system_server）。
 *
 * <p>只作用于合上时外屏（逻辑显示 1208 × 1392）上的普通应用窗口：
 * <ul>
 *   <li>全屏：让窗口管理认为应用请求隐藏状态栏（{@code getRequestedVisibleTypes} 去掉 statusBars），外屏不再显示状态栏。</li>
 *   <li>去留白：发给应用的 InsetsState 里状态栏来源压到顶部 30 px（外屏桌面压到 0）。</li>
 * </ul>
 * 声明了 {@code miui.supportFlipFullScreen=0} 的原生外屏页面保持原样；展开后显示 0 变为内屏尺寸，自动不再生效。
 * 已打开的应用需重开才会拿到新的 Insets。
 */
final class CoverFullscreen {
    private static final String TAG = "MF2P.Fullscreen";
    private static final String LAUNCHER = "com.miui.fliphome";
    private static final String NATIVE_META = "miui.supportFlipFullScreen";
    private static final Set<String> EXCLUDED = Set.of("android", "com.android.systemui", "com.miui.home",
            "io.github.qiaozhi94.mixflip2pill");
    private static final int STATUS = WindowInsets.Type.statusBars();

    private final XposedInterface x;
    private final BooleanSupplier fullscreen;
    private final BooleanSupplier topGap;
    private final InsetsStrip strip;
    private final Map<String, Boolean> nativeCache = new ConcurrentHashMap<>();

    private Field attrs;
    private Field activityRecord;
    private Field requestedVisibleTypes;
    private Field activityComponent;
    private Method getDisplayContent;
    private Method getWindowingMode;
    private Method getOwningPackage;
    private Method tokenDisplayContent;
    private Method tokenWindowType;
    private Method tokenAsActivityRecord;
    private Method getDisplayInfo;
    private Field logicalWidth;
    private Field logicalHeight;
    private Field rootField;
    private Method rootGetDisplayContent;
    private Method dcGetWindowToken;

    CoverFullscreen(XposedInterface x, BooleanSupplier fullscreen, BooleanSupplier topGap) throws ReflectiveOperationException {
        this.x = x;
        this.fullscreen = fullscreen;
        this.topGap = topGap;
        this.strip = new InsetsStrip();
    }

    void install(ClassLoader cl) throws ReflectiveOperationException {
        Class<?> ws = cl.loadClass("com.android.server.wm.WindowState");
        Class<?> wc = cl.loadClass("com.android.server.wm.WindowContainer");
        Class<?> token = cl.loadClass("com.android.server.wm.WindowToken");
        Class<?> dc = cl.loadClass("com.android.server.wm.DisplayContent");
        Class<?> ar = cl.loadClass("com.android.server.wm.ActivityRecord");
        Class<?> cc = cl.loadClass("com.android.server.wm.ConfigurationContainer");
        Class<?> wms = cl.loadClass("com.android.server.wm.WindowManagerService");
        Class<?> rwc = cl.loadClass("com.android.server.wm.RootWindowContainer");
        Class<?> policy = cl.loadClass("com.android.server.wm.InsetsPolicy");
        Class<?> state = Class.forName("android.view.InsetsState");
        Class<?> displayInfo = Class.forName("android.view.DisplayInfo");

        attrs = field(ws, "mAttrs");
        activityRecord = field(ws, "mActivityRecord");
        requestedVisibleTypes = field(ws, "mRequestedVisibleTypes");
        activityComponent = field(ar, "mActivityComponent");
        getDisplayContent = method(wc, "getDisplayContent");
        getWindowingMode = method(cc, "getWindowingMode");
        getOwningPackage = method(ws, "getOwningPackage");
        tokenDisplayContent = getDisplayContent;
        tokenWindowType = method(token, "getWindowType");
        tokenAsActivityRecord = method(wc, "asActivityRecord");
        getDisplayInfo = method(dc, "getDisplayInfo");
        logicalWidth = field(displayInfo, "logicalWidth");
        logicalHeight = field(displayInfo, "logicalHeight");
        rootField = field(wms, "mRoot");
        rootGetDisplayContent = method(rwc, "getDisplayContent", int.class);
        dcGetWindowToken = method(dc, "getWindowToken", IBinder.class);

        // 发给应用的 InsetsState：返回改写后的副本
        for (Method m : ws.getDeclaredMethods()) {
            String n = m.getName();
            if ((n.equals("getInsetsState") || n.equals("getInsetsStateWithVisibilityOverride"))
                    && m.getReturnType() == state) {
                x.hook(m).intercept(chain -> {
                    Object r = chain.proceed();
                    int top = topPx(chain.getThisObject());
                    return top == NONE || r == null ? r : safeCopy(r, top);
                });
            }
        }
        x.hook(ws.getDeclaredMethod("fillInsetsState", state, boolean.class)).intercept(chain -> {
            Object r = chain.proceed();
            int top = topPx(chain.getThisObject());
            if (top != NONE) safeStrip(chain.getArg(0), top);
            return r;
        });
        // 窗口还没加上时的窗口尺寸查询（WindowManager.getCurrentWindowMetrics 等）
        x.hook(wms.getDeclaredMethod("getWindowInsets", int.class, IBinder.class, state)).intercept(chain -> {
            Object r = chain.proceed();
            if (Binder.getCallingUid() % 100000 >= 10000) {
                int top = topPxForToken(chain.getThisObject(), (int) chain.getArg(0), (IBinder) chain.getArg(1));
                if (top != NONE) safeStrip(chain.getArg(2), top);
            }
            return r;
        });
        x.hook(policy.getDeclaredMethod("getInsetsForWindowMetrics", token, state)).intercept(chain -> {
            Object r = chain.proceed();
            int top = topPxForToken(chain.getArg(0));
            if (top != NONE) safeStrip(chain.getArg(1), top);
            return r;
        });
        // 全屏：当作应用请求隐藏了状态栏
        x.hook(ws.getDeclaredMethod("getRequestedVisibleTypes")).intercept(chain -> {
            int r = (int) chain.proceed();
            return hideStatus(chain.getThisObject()) ? r & ~STATUS : r;
        });
        x.hook(ws.getDeclaredMethod("isRequestedVisible", int.class)).intercept(chain -> {
            Object w = chain.getThisObject();
            if (!hideStatus(w)) return chain.proceed();
            try {
                int types = (int) chain.getArg(0);
                return (requestedVisibleTypes.getInt(w) & types & ~STATUS) != 0;
            } catch (Throwable t) {
                return chain.proceed();
            }
        });

        // 上面几个是很短的方法，AOT 编译的调用方可能把它们内联进去而绕过 Hook；让相关调用方改走解释执行
        int deopt = 0;
        for (String name : new String[]{"com.android.server.wm.WindowState", "com.android.server.wm.DisplayPolicy",
                "com.android.server.wm.InsetsPolicy", "com.android.server.wm.InsetsStateController",
                "com.android.server.wm.InsetsSourceProvider", "com.android.server.wm.WindowManagerService"}) {
            Class<?> c = cl.loadClass(name);
            for (Method m : c.getDeclaredMethods()) {
                if (Modifier.isAbstract(m.getModifiers()) || Modifier.isNative(m.getModifiers())) continue;
                String n = m.getName();
                if (n.contains("Insets") || n.contains("ControlTarget") || n.contains("RequestedVisible")
                        || n.equals("layoutWindowLw") || n.equals("applyPostLayoutPolicyLw") || n.equals("updateSystemBars")
                        || n.equals("updateClientVisibility") || n.equals("setClientVisible") || n.equals("updateVisibility")
                        || n.equals("reportResized") || n.equals("relayoutWindow") || n.equals("addWindow")) {
                    if (x.deoptimize(m)) deopt++;
                }
            }
        }
        x.log(Log.INFO, TAG, "cover fullscreen hooks installed, deoptimized " + deopt + " callers");
    }

    private static final int NONE = Integer.MIN_VALUE;
    private volatile boolean reportedFailure;

    /**
     * 这些 Hook 跑在窗口管理的核心路径上：任何异常都不能往外抛（会让 system_server 崩溃），
     * 出错时保持原状态并只记一次日志。
     */
    private Object safeCopy(Object state, int top) {
        try {
            return strip.copyStripped(state, top);
        } catch (Throwable t) {
            reportOnce(t);
            return state;
        }
    }

    private void safeStrip(Object state, int top) {
        try {
            strip.stripInPlace(state, top);
        } catch (Throwable t) {
            reportOnce(t);
        }
    }

    private void reportOnce(Throwable t) {
        if (reportedFailure) return;
        reportedFailure = true;
        x.log(Log.ERROR, TAG, "insets rewrite failed, leaving insets untouched", t);
    }

    /** 该窗口应改写成的顶部高度；不处理时返回 NONE。 */
    private int topPx(Object w) {
        try {
            if (!fullscreen.getAsBoolean() || !eligible(w)) return NONE;
            String pkg = (String) getOwningPackage.invoke(w);
            if (LAUNCHER.equals(pkg)) return 0;
            return topGap.getAsBoolean() ? Features.COVER_TOP_GAP_PX : NONE;
        } catch (Throwable t) {
            return NONE;
        }
    }

    private boolean hideStatus(Object w) {
        try {
            return fullscreen.getAsBoolean() && eligible(w);
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean eligible(Object w) throws ReflectiveOperationException {
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) attrs.get(w);
        if (lp == null) return false;
        int type = lp.type;
        if (!(type >= 1 && type <= 99) && !(type >= 1000 && type <= 1999)) return false;
        Object record = activityRecord.get(w);
        if (record == null) return false;
        int mode = (int) getWindowingMode.invoke(w);
        if (mode != 0 && mode != 1 && mode != 6) return false;
        if (!onCover(getDisplayContent.invoke(w))) return false;
        String pkg = (String) getOwningPackage.invoke(w);
        if (pkg == null || EXCLUDED.contains(pkg)) return false;
        return LAUNCHER.equals(pkg) || !isNativeCover((ComponentName) activityComponent.get(record));
    }

    private int topPxForToken(Object wmsInstance, int displayId, IBinder binder) {
        try {
            if (binder == null) return NONE;
            Object root = rootField.get(wmsInstance);
            Object dc = rootGetDisplayContent.invoke(root, displayId);
            if (dc == null) return NONE;
            return topPxForToken(dcGetWindowToken.invoke(dc, binder));
        } catch (Throwable t) {
            return NONE;
        }
    }

    private int topPxForToken(Object token) {
        try {
            if (token == null || !fullscreen.getAsBoolean()) return NONE;
            int type = (int) tokenWindowType.invoke(token);
            if (!(type >= 1 && type <= 99)) return NONE;
            Object record = tokenAsActivityRecord.invoke(token);
            if (record == null || !onCover(tokenDisplayContent.invoke(token))) return NONE;
            ComponentName cn = (ComponentName) activityComponent.get(record);
            String pkg = cn == null ? null : cn.getPackageName();
            if (pkg == null || EXCLUDED.contains(pkg)) return NONE;
            if (LAUNCHER.equals(pkg)) return 0;
            if (isNativeCover(cn)) return NONE;
            return topGap.getAsBoolean() ? Features.COVER_TOP_GAP_PX : NONE;
        } catch (Throwable t) {
            return NONE;
        }
    }

    /** 合上时外屏是显示 0，逻辑尺寸 1208 × 1392（横竖任一方向）。 */
    private boolean onCover(Object displayContent) throws ReflectiveOperationException {
        if (displayContent == null) return false;
        Object info = getDisplayInfo.invoke(displayContent);
        int w = logicalWidth.getInt(info);
        int h = logicalHeight.getInt(info);
        return (w == CoverGeometry.WIDTH && h == CoverGeometry.HEIGHT) || (w == CoverGeometry.HEIGHT && h == CoverGeometry.WIDTH);
    }

    /** 声明了 miui.supportFlipFullScreen=0 的页面是原生适配外屏的，不改。按组件缓存。 */
    private boolean isNativeCover(ComponentName cn) {
        if (cn == null) return false;
        return nativeCache.computeIfAbsent(cn.flattenToString(), k -> {
            long id = Binder.clearCallingIdentity();
            try {
                Context ctx = systemContext();
                if (ctx == null) return false;
                ActivityInfo ai = ctx.getPackageManager().getActivityInfo(cn,
                        PackageManager.ComponentInfoFlags.of(PackageManager.GET_META_DATA));
                return declaresNative(ai.metaData) || declaresNative(ai.applicationInfo.metaData);
            } catch (Throwable t) {
                return false;
            } finally {
                Binder.restoreCallingIdentity(id);
            }
        });
    }

    private static boolean declaresNative(Bundle meta) {
        return meta != null && meta.containsKey(NATIVE_META) && meta.getInt(NATIVE_META, -1) == 0;
    }

    private static Context systemContext() throws ReflectiveOperationException {
        Class<?> at = Class.forName("android.app.ActivityThread");
        Object thread = at.getMethod("currentActivityThread").invoke(null);
        return thread == null ? null : (Context) at.getMethod("getSystemContext").invoke(thread);
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // 往父类找
            }
        }
        throw new NoSuchFieldException(c.getName() + "." + name);
    }

    private static Method method(Class<?> c, String name, Class<?>... params) throws NoSuchMethodException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
                // 往父类找
            }
        }
        throw new NoSuchMethodException(c.getName() + "." + name);
    }
}
