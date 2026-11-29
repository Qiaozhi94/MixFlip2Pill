package io.github.qiaozhi94.mixflip2pill;

import android.graphics.Region;
import android.os.Handler;
import android.util.Log;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/**
 * 外屏应用全屏的系统界面部分：合上时把外屏状态栏画成透明，并把它的触摸区域缩到顶边一条。
 *
 * <p>system_server 已让窗口管理把状态栏当作被应用隐藏（见 {@link CoverFullscreen}），但小米外屏状态栏
 * 不跟随这个控制，仍然显示（时间 + 当前应用名 + 图标）。这里在系统界面里直接遮住它：
 * <ul>
 *   <li>{@code WindowManagerGlobal.addView} 捕获外屏上的状态栏根视图；</li>
 *   <li>{@code View.setAlpha} 对这些视图在遮罩期间强制为 0，解除时恢复系统最后一次设置的值；</li>
 *   <li>{@code ViewTreeObserver.dispatchOnComputeInternalInsets} 把可触摸区域改为顶边 {@link #PULL_EDGE_PX} px，
 *       看不见的状态栏不再挡住应用顶部的点按，顶边仍可下拉通知栏。</li>
 * </ul>
 */
final class StatusBarMask {
    private static final String TAG = "MF2P.Mask";
    private static final int PULL_EDGE_PX = 18;
    private static final int TOUCHABLE_INSETS_REGION = 3;

    /** 捕获到的状态栏根视图 → 系统最后一次给它设的透明度。 */
    private final Map<View, Float> bars = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<ViewTreeObserver, View> observers = Collections.synchronizedMap(new WeakHashMap<>());
    private final ThreadLocal<Boolean> ownAlpha = new ThreadLocal<>();
    private final BooleanSupplier enabled;
    private final Handler main;

    private Method setTouchableInsets;
    private Field touchableRegion;
    private Method addInsetsListener;
    private Class<?> insetsListenerType;
    private volatile boolean masked;
    /** 上次实际应用到视图上的状态；null 表示还没应用过。 */
    private Boolean applied;

    StatusBarMask(BooleanSupplier enabled, Handler main) {
        this.enabled = enabled;
        this.main = main;
    }

    void install(XposedInterface x) throws ReflectiveOperationException {
        Class<?> global = Class.forName("android.view.WindowManagerGlobal");
        Class<?> info = Class.forName("android.view.ViewTreeObserver$InternalInsetsInfo");
        insetsListenerType = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener");
        setTouchableInsets = info.getDeclaredMethod("setTouchableInsets", int.class);
        setTouchableInsets.setAccessible(true);
        touchableRegion = info.getDeclaredField("touchableRegion");
        touchableRegion.setAccessible(true);
        addInsetsListener = ViewTreeObserver.class.getDeclaredMethod("addOnComputeInternalInsetsListener", insetsListenerType);
        addInsetsListener.setAccessible(true);

        for (Method m : global.getDeclaredMethods()) {
            if (!m.getName().equals("addView")) continue;
            Class<?>[] p = m.getParameterTypes();
            if (p.length < 2 || p[0] != View.class || p[1] != ViewGroup.LayoutParams.class) continue;
            x.hook(m).intercept(chain -> {
                Object r = chain.proceed();
                if (chain.getArg(0) instanceof View v && chain.getArg(1) instanceof WindowManager.LayoutParams lp
                        && lp.type == WindowManager.LayoutParams.TYPE_STATUS_BAR) {
                    main.post(() -> capture(v));
                }
                return r;
            });
        }
        x.hook(View.class.getDeclaredMethod("setAlpha", float.class)).intercept(chain -> {
            Object self = chain.getThisObject();
            if (Boolean.TRUE.equals(ownAlpha.get()) || !bars.containsKey(self)) return chain.proceed();
            bars.put((View) self, (Float) chain.getArg(0));
            return masked ? chain.proceed(new Object[]{0f}) : chain.proceed();
        });
        x.hook(ViewTreeObserver.class.getDeclaredMethod("dispatchOnComputeInternalInsets", info)).intercept(chain -> {
            Object r = chain.proceed();
            if (masked && observers.containsKey(chain.getThisObject())) {
                try {
                    Object i = chain.getArg(0);
                    setTouchableInsets.invoke(i, TOUCHABLE_INSETS_REGION);
                    ((Region) touchableRegion.get(i)).set(0, 0, CoverGeometry.WIDTH, PULL_EDGE_PX);
                } catch (Throwable t) {
                    Log.w(TAG, "touch region override failed", t);
                }
            }
            return r;
        });
        Log.i(TAG, "status bar mask hooks installed");
    }

    private void capture(View v) {
        if (bars.containsKey(v)) return;
        bars.put(v, v.getAlpha());
        try {
            // ViewRootImpl 只有在有监听器时才会计算并上报可触摸区域；挂一个空监听器保证我们的改写会被用上
            Object listener = Proxy.newProxyInstance(insetsListenerType.getClassLoader(),
                    new Class<?>[]{insetsListenerType}, (proxy, method, args) -> null);
            ViewTreeObserver o = v.getViewTreeObserver();
            addInsetsListener.invoke(o, listener);
            observers.put(o, v);
        } catch (Throwable t) {
            Log.w(TAG, "attach insets listener failed", t);
        }
        Log.i(TAG, "captured status bar on display " + (v.getDisplay() == null ? "?" : v.getDisplay().getDisplayId()));
        applied = null;
        refresh();
    }

    /** 重新判断是否遮罩，并把结果应用到所有捕获的状态栏。配置、显示或开合变化时调用。 */
    void refresh() {
        main.post(() -> {
            synchronized (bars) {
                for (Map.Entry<View, Float> e : bars.entrySet()) {
                    View v = e.getKey();
                    boolean on = enabled.getAsBoolean() && onCover(v.getDisplay());
                    // 显示器变化回调很频繁（亮度、刷新率），状态没变就不动
                    if (applied != null && applied == on) continue;
                    applied = on;
                    masked = on;
                    Log.i(TAG, on ? "masking cover status bar" : "status bar mask released");
                    ownAlpha.set(true);
                    try {
                        v.setAlpha(on ? 0f : e.getValue());
                    } finally {
                        ownAlpha.set(false);
                    }
                    // 让 ViewRootImpl 重新计算并上报可触摸区域
                    v.requestLayout();
                }
            }
        });
    }

    private static boolean onCover(Display d) {
        return d != null && CoverGeometry.isCoverDisplay(d)
                && d.getDisplayId() == Display.DEFAULT_DISPLAY;
    }
}
