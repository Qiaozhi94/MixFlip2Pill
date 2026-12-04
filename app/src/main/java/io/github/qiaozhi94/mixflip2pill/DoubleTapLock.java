package io.github.qiaozhi94.mixflip2pill;

import android.app.Activity;
import android.content.Intent;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * 外屏桌面双击空白处锁屏（外屏桌面 com.miui.fliphome 进程）。
 *
 * <p>只旁听 {@code FlipLauncher.dispatchTouchEvent}，不吞事件：两次轻点间隔不超过系统双击时长、位置相近，
 * 且都没落在图标、文件夹、长按菜单、卡片或最近任务上，就广播给系统界面锁屏。外屏桌面没有关屏权限
 * （DEVICE_POWER），系统界面有；系统界面只接收持有 STATUS_BAR_SERVICE 的发送方（外屏桌面持有）。
 */
final class DoubleTapLock {
    static final String ACTION_LOCK = "io.github.qiaozhi94.mixflip2pill.LOCK_SCREEN";
    /** 广播双方都要求的权限：外屏桌面和系统界面都持有，普通应用没有。 */
    static final String PERMISSION = "android.permission.STATUS_BAR_SERVICE";
    private static final String TAG = "MF2P.Tap";
    /** 这些控件上的点按交给桌面自己处理，不算空白处。按类名片段匹配。 */
    private static final String[] NOT_EMPTY = {"LauncherAppItem", "ShortcutMenu", "Folder", "WidgetPagerView",
            "RecentsContainer", "TaskView"};

    private final BooleanSupplier enabled;

    private float downX, downY;
    private long downTime;
    private boolean downOnEmpty;
    private long lastTapUp;
    private float lastTapX, lastTapY;

    private DoubleTapLock(BooleanSupplier enabled) {
        this.enabled = enabled;
    }

    static void install(XposedInterface x, ClassLoader cl, BooleanSupplier enabled) {
        DoubleTapLock lock = new DoubleTapLock(enabled);
        try {
            Method m = cl.loadClass("com.miui.fliphome.FlipLauncher").getDeclaredMethod("dispatchTouchEvent", MotionEvent.class);
            x.hook(m).intercept(chain -> {
                try {
                    lock.onTouch((Activity) chain.getThisObject(), (MotionEvent) chain.getArg(0));
                } catch (Throwable t) {
                    Log.w(TAG, "double-tap check failed", t);
                }
                return chain.proceed();
            });
            Log.i(TAG, "double-tap lock hook installed");
        } catch (Throwable t) {
            Log.e(TAG, "double-tap lock hook failed", t);
        }
    }

    private void onTouch(Activity a, MotionEvent ev) {
        if (!enabled.getAsBoolean()) return;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                downX = ev.getRawX();
                downY = ev.getRawY();
                downTime = ev.getEventTime();
                downOnEmpty = isEmptyAt(a.getWindow().getDecorView(), (int) downX, (int) downY);
            }
            case MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                downOnEmpty = false;
                lastTapUp = 0;
            }
            case MotionEvent.ACTION_UP -> {
                ViewConfiguration vc = ViewConfiguration.get(a);
                int slop = vc.getScaledTouchSlop();
                boolean tap = downOnEmpty
                        && Math.abs(ev.getRawX() - downX) <= slop && Math.abs(ev.getRawY() - downY) <= slop
                        && ev.getEventTime() - downTime <= ViewConfiguration.getTapTimeout() * 3L;
                Verbose.log(TAG, "up: emptyDown=" + downOnEmpty + " tap=" + tap);
                if (!tap) {
                    lastTapUp = 0;
                    return;
                }
                int near = vc.getScaledDoubleTapSlop();
                boolean second = lastTapUp != 0 && downTime - lastTapUp <= ViewConfiguration.getDoubleTapTimeout()
                        && Math.abs(downX - lastTapX) <= near && Math.abs(downY - lastTapY) <= near;
                if (second) {
                    lastTapUp = 0;
                    Intent i = new Intent(ACTION_LOCK).setPackage("com.android.systemui");
                    a.sendBroadcast(i, PERMISSION);
                    Log.i(TAG, "double-tap on empty cover desktop -> lock");
                } else {
                    lastTapUp = ev.getEventTime();
                    lastTapX = downX;
                    lastTapY = downY;
                }
            }
            default -> { }
        }
    }

    /** 屏幕坐标 (x, y) 下面没有图标、文件夹、菜单、卡片或最近任务。 */
    private static boolean isEmptyAt(View root, int x, int y) {
        if (root == null || root.getVisibility() != View.VISIBLE) return true;
        int[] loc = new int[2];
        root.getLocationOnScreen(loc);
        if (x < loc[0] || y < loc[1] || x >= loc[0] + root.getWidth() || y >= loc[1] + root.getHeight()) return true;
        String name = root.getClass().getName();
        for (String s : NOT_EMPTY) if (name.contains(s)) return false;
        if (root instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) {
                if (!isEmptyAt(g.getChildAt(i), x, y)) return false;
            }
        }
        return true;
    }
}
