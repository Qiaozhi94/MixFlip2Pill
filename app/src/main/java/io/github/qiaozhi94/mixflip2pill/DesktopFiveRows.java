package io.github.qiaozhi94.mixflip2pill;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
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
 * 外屏桌面一屏正好五排图标、上下对称（外屏桌面 com.miui.fliphome 进程）。
 *
 * <p>原生布局（2026-12-05 实测）：列表外层回弹容器（SpringBackLayout）比桌面区多伸出 70 px，列表在屏幕上的
 * 顶边是 y -20（只有 y 50 以下可见）；顶部占位 162 px，每格 286 px、排间距 5 px，一屏约 4.7 排，底部露半排。格子尺寸写在布局文件里，这里在 {@code FlipLauncherAdapter.onCreateViewHolder}
 * 之后改视图：每格高 {@link #ROW_HEIGHT}，顶部占位缩到让首排上方和末排下方留白相等；格子里图标缩到
 * {@link #ICON_SIZE}，名称位置不动；列表在第五排底边处裁掉，下方留白里不露下一排。关掉开关时恢复原尺寸、去掉裁剪。
 */
final class DesktopFiveRows {
    private static final String TAG = "MF2P.Rows";
    private static final String ADAPTER = "com.miui.fliphome.adapter.FlipLauncherAdapter";
    private static final int TYPE_HEADER = 0;
    private static final int TYPE_EDIT = 2;

    /** 列表顶端在屏幕上的位置：桌面区顶边 50，回弹容器再往上伸 70。 */
    static final int LIST_TOP = -20;
    /** 顶部占位和首排之间、各排之间的间距。 */
    static final int ROW_GAP = 5;
    static final int ROWS = 5;
    static final int ROW_HEIGHT = 254;
    static final int ICON_SIZE = 178;
    static final int ICON_TOP = 6;
    /** 首排上方 = 末排下方：(屏高 - 五排 - 四个排间距) / 2，再扣掉列表顶端和首排前的间距。 */
    static final int HEADER_HEIGHT = headerHeight(CoverGeometry.HEIGHT);

    static int headerHeight(int screenHeight) {
        int gap = (screenHeight - ROWS * ROW_HEIGHT - (ROWS - 1) * ROW_GAP) / 2;
        return Math.max(1, gap - LIST_TOP - ROW_GAP);
    }

    /** 首排在屏幕上的顶边。 */
    static int firstRowTop() {
        return LIST_TOP + HEADER_HEIGHT + ROW_GAP;
    }

    /** 第五排在屏幕上的底边。 */
    static int lastRowBottom() {
        return firstRowTop() + ROWS * ROW_HEIGHT + (ROWS - 1) * ROW_GAP;
    }

    private final BooleanSupplier enabled;
    private final Handler main = new Handler(Looper.getMainLooper());
    /** 改过的视图 → 原尺寸 {高, 图标宽, 图标高, 图标上边距}；值为 null 表示还没改过。 */
    private final Map<View, int[]> headers = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View, int[]> items = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View, Boolean> lists = Collections.synchronizedMap(new WeakHashMap<>());
    private Field itemView;
    private Field appIcon;

    private DesktopFiveRows(BooleanSupplier enabled) {
        this.enabled = enabled;
    }

    static DesktopFiveRows install(XposedInterface x, ClassLoader cl, BooleanSupplier enabled) {
        DesktopFiveRows rows = new DesktopFiveRows(enabled);
        try {
            Class<?> adapter = cl.loadClass(ADAPTER);
            rows.itemView = cl.loadClass("androidx.recyclerview.widget.RecyclerView$ViewHolder").getDeclaredField("itemView");
            rows.itemView.setAccessible(true);
            rows.appIcon = cl.loadClass("com.miui.fliphome.view.LauncherAppItem").getDeclaredField("mAppIcon");
            rows.appIcon.setAccessible(true);
            Method create = adapter.getDeclaredMethod("onCreateViewHolder", ViewGroup.class, int.class);
            x.hook(create).intercept(chain -> {
                Object holder = chain.proceed();
                try {
                    int type = (int) chain.getArg(1);
                    View v = (View) rows.itemView.get(holder);
                    if (chain.getArg(0) instanceof View list && rows.lists.put(list, Boolean.TRUE) == null) {
                        rows.applyClip(list);
                    }
                    if (type == TYPE_HEADER) {
                        rows.headers.put(v, null);
                        rows.applyHeader(v);
                    } else if (type != TYPE_EDIT) {
                        rows.items.put(v, null);
                        rows.applyItem(v);
                    }
                } catch (Throwable t) {
                    Log.e(TAG, "five rows apply failed", t);
                }
                return holder;
            });
            Log.i(TAG, "desktop five rows hook installed");
            return rows;
        } catch (Throwable t) {
            Log.e(TAG, "desktop five rows hook failed", t);
            return null;
        }
    }

    void refreshAll() {
        main.post(() -> {
            for (View v : snapshot(headers)) applyHeader(v);
            for (View v : snapshot(items)) applyItem(v);
            for (View v : snapshot(lists)) applyClip(v);
        });
    }

    /** 列表在屏幕上的顶边是 {@link #LIST_TOP}，第五排底边换成列表内坐标就是裁剪线。 */
    private void applyClip(View list) {
        list.setClipBounds(enabled.getAsBoolean()
                ? new android.graphics.Rect(-100_000, -100_000, 100_000, lastRowBottom() - LIST_TOP)
                : null);
    }

    private static <V> List<View> snapshot(Map<View, V> m) {
        synchronized (m) {
            return new ArrayList<>(m.keySet());
        }
    }

    private void applyHeader(View v) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp == null) return;
        int[] orig = headers.get(v);
        if (enabled.getAsBoolean()) {
            if (orig == null) headers.put(v, new int[]{lp.height});
            lp.height = HEADER_HEIGHT;
        } else if (orig != null) {
            lp.height = orig[0];
            headers.put(v, null);
        } else {
            return;
        }
        v.setLayoutParams(lp);
    }

    private void applyItem(View v) {
        try {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            View icon = (View) appIcon.get(v);
            if (lp == null || icon == null || !(icon.getLayoutParams() instanceof ViewGroup.MarginLayoutParams ilp)) return;
            int[] orig = items.get(v);
            if (enabled.getAsBoolean()) {
                if (orig == null) items.put(v, new int[]{lp.height, ilp.width, ilp.height, ilp.topMargin});
                lp.height = ROW_HEIGHT;
                ilp.width = ICON_SIZE;
                ilp.height = ICON_SIZE;
                ilp.topMargin = ICON_TOP;
            } else if (orig != null) {
                lp.height = orig[0];
                ilp.width = orig[1];
                ilp.height = orig[2];
                ilp.topMargin = orig[3];
                items.put(v, null);
            } else {
                return;
            }
            icon.setLayoutParams(ilp);
            v.setLayoutParams(lp);
        } catch (Throwable t) {
            Log.e(TAG, "five rows item failed", t);
        }
    }
}
