package io.github.qiaozhi94.mixflip2pill;

import android.annotation.SuppressLint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Region;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.BooleanSupplier;

/**
 * 长按药丸（系统界面进程）。
 *
 * <p>药丸窗口盖在右列下半部分，整块可点会挡住下面的桌面和应用。这里只让药丸线两侧各 {@link #BAND} px 的
 * 一圈接收触摸：窗口本身可触摸，但通过 {@code ViewTreeObserver} 的内部插图回调把可触摸区域设成这一圈，
 * 其余部分照旧穿透；功能关闭或药丸隐藏时可触摸区域为空。在这一圈里按住超过系统长按时长就震动一下并回调。
 */
final class PillTouch {
    private static final String TAG = "MF2P.Touch";
    /** 药丸线两侧可触摸的宽度。外侧往左最多到 1009 - 182 - 30 = 797，几乎不碰桌面第三列（右缘 799）。 */
    static final int BAND = 30;
    private static final int TOUCHABLE_INSETS_REGION = 3;

    private PillTouch() {}

    /** 药丸线那一圈在窗口坐标里的区域。 */
    static Region ring(boolean inverted, int width, int height) {
        float r = CoverGeometry.PILL_RADIUS;
        RectF pill = inverted
                ? new RectF(CoverGeometry.WIDTH - (CoverGeometry.AXIS_X + r), CoverGeometry.TOP_LENS_Y - r - CoverGeometry.INVERT_DY,
                        CoverGeometry.WIDTH - (CoverGeometry.AXIS_X - r), CoverGeometry.BOTTOM_LENS_Y + r - CoverGeometry.INVERT_DY)
                : new RectF(CoverGeometry.AXIS_X - r, CoverGeometry.TOP_LENS_Y - r,
                        CoverGeometry.AXIS_X + r, CoverGeometry.BOTTOM_LENS_Y + r);
        pill.offset(-(inverted ? CoverGeometry.INVERTED_WINDOW_LEFT : CoverGeometry.WINDOW_LEFT),
                -(inverted ? CoverGeometry.INVERTED_WINDOW_TOP : CoverGeometry.WINDOW_TOP));
        RectF outer = new RectF(pill);
        outer.inset(-BAND, -BAND);
        RectF inner = new RectF(pill);
        inner.inset(BAND, BAND);
        Path ring = new Path();
        ring.addRoundRect(outer, r + BAND, r + BAND, Path.Direction.CW);
        Path hole = new Path();
        hole.addRoundRect(inner, r - BAND, r - BAND, Path.Direction.CW);
        ring.op(hole, Path.Op.DIFFERENCE);
        Region out = new Region();
        out.setPath(ring, new Region(0, 0, width, height));
        return out;
    }

    /** 给药丸视图挂上可触摸区域和长按；active 为假时整块穿透。 */
    @SuppressLint("ClickableViewAccessibility")
    static void attach(View view, boolean inverted, BooleanSupplier active, Runnable onLongPress) {
        try {
            Class<?> infoType = Class.forName("android.view.ViewTreeObserver$InternalInsetsInfo");
            Class<?> listenerType = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener");
            Method setInsets = infoType.getDeclaredMethod("setTouchableInsets", int.class);
            Field region = infoType.getDeclaredField("touchableRegion");
            setInsets.setAccessible(true);
            region.setAccessible(true);
            Method add = ViewTreeObserver.class.getDeclaredMethod("addOnComputeInternalInsetsListener", listenerType);
            add.setAccessible(true);
            Region[] cache = new Region[1];
            Object listener = Proxy.newProxyInstance(listenerType.getClassLoader(), new Class<?>[]{listenerType},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "onComputeInternalInsets" -> {
                                setInsets.invoke(args[0], TOUCHABLE_INSETS_REGION);
                                Region r = (Region) region.get(args[0]);
                                if (!active.getAsBoolean() || view.getVisibility() != View.VISIBLE) {
                                    r.setEmpty();
                                    return null;
                                }
                                if (cache[0] == null) cache[0] = ring(inverted, view.getWidth(), view.getHeight());
                                r.set(cache[0]);
                                return null;
                            }
                            case "equals" -> {
                                return proxy == args[0];
                            }
                            case "hashCode" -> {
                                return System.identityHashCode(proxy);
                            }
                            case "toString" -> {
                                return "MF2P pill touch region";
                            }
                            default -> {
                                return null;
                            }
                        }
                    });
            add.invoke(view.getViewTreeObserver(), listener);
        } catch (Throwable t) {
            Log.e(TAG, "pill touch region failed, pill stays untouchable", t);
            return;
        }

        int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        float[] down = new float[2];
        Runnable fire = () -> {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            onLongPress.run();
        };
        view.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    down[0] = e.getX();
                    down[1] = e.getY();
                    v.postDelayed(fire, ViewConfiguration.getLongPressTimeout());
                }
                case MotionEvent.ACTION_MOVE -> {
                    if (Math.abs(e.getX() - down[0]) > slop || Math.abs(e.getY() - down[1]) > slop) v.removeCallbacks(fire);
                }
                case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> v.removeCallbacks(fire);
                default -> { }
            }
            return true;
        });
    }
}
