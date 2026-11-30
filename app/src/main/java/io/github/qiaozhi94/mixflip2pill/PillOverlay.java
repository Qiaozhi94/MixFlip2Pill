package io.github.qiaozhi94.mixflip2pill;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.Surface;
import android.view.WindowManager;

/**
 * 在系统界面进程里管理外屏上的药丸悬浮窗：外屏点亮且正握或倒置（转 180°）时显示，转方向时按新位置重建，横屏时移除。
 * 窗口只显示、不接收触摸，不影响下拉通知等手势。
 */
final class PillOverlay {
    private static final String TAG = "MF2P.Overlay";

    private final Context appContext;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final DisplayManager displayManager;

    private WindowManager windowManager;
    private PillView view;
    private int attachedDisplayId = Display.INVALID_DISPLAY;
    private int attachedRotation = Surface.ROTATION_0;
    private final FaceDataSource dataSource;
    private FaceData latest;
    private final SharedPreferences prefs;
    private PillConfig config = PillConfig.DEFAULT;
    private boolean wallpaperLight;
    /** 实际取样到的药丸背景深浅；null 表示还没取样到，先用壁纸颜色提示。 */
    private Boolean sampledLight;
    private final BackgroundSampler sampler = new BackgroundSampler(main, light -> {
        sampledLight = light;
        applyConfig();
    });
    // 远程配置只持有监听器的弱引用，必须存成字段
    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (sp, key) -> main.post(this::reloadConfig);
    private final WallpaperManager.OnColorsChangedListener colorsListener = (colors, which) -> {
        if ((which & WallpaperManager.FLAG_SYSTEM) != 0) {
            wallpaperLight = isLight(colors);
            applyConfig();
        }
    };

    private final DisplayManager.DisplayListener listener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int displayId) { refresh(); }
        @Override public void onDisplayRemoved(int displayId) { refresh(); }
        @Override public void onDisplayChanged(int displayId) { refresh(); }
    };

    /** prefs 为 null 时（框架不支持远程配置）一直用默认设置。 */
    PillOverlay(Context appContext, SharedPreferences prefs) {
        this.appContext = appContext;
        this.prefs = prefs;
        this.displayManager = appContext.getSystemService(DisplayManager.class);
        this.dataSource = new FaceDataSource(appContext, main, this::onData);
    }

    void start() {
        if (displayManager == null) {
            Log.w(TAG, "DisplayManager unavailable");
            return;
        }
        displayManager.registerDisplayListener(listener, main);
        try {
            dataSource.start();
        } catch (RuntimeException e) {
            Log.e(TAG, "data source failed", e);
        }
        try {
            WallpaperManager wm = appContext.getSystemService(WallpaperManager.class);
            if (wm != null) {
                wallpaperLight = isLight(wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM));
                wm.addOnColorsChangedListener(colorsListener, main);
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "wallpaper colors unavailable", e);
        }
        if (prefs != null) prefs.registerOnSharedPreferenceChangeListener(prefsListener);
        reloadConfig();
        refresh();
    }

    private static boolean isLight(WallpaperColors colors) {
        return colors != null && (colors.getColorHints() & WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0;
    }

    private void reloadConfig() {
        try {
            config = prefs == null ? PillConfig.DEFAULT : PillConfig.fromMap(prefs.getAll());
        } catch (RuntimeException e) {
            Log.e(TAG, "read config failed", e);
            config = PillConfig.DEFAULT;
        }
        if (view != null) {
            if (config.wallpaper == PillConfig.Wallpaper.AUTO) sampler.start(view, windowRect(attachedRotation));
            else sampler.stop();
        }
        applyConfig();
    }

    private boolean lightWallpaper() {
        return switch (config.wallpaper) {
            case LIGHT -> true;
            case DARK -> false;
            case AUTO -> sampledLight != null ? sampledLight : wallpaperLight;
        };
    }

    private void applyConfig() {
        if (view != null) view.setConfig(config, lightWallpaper());
    }

    private void onData(FaceData data) {
        latest = data;
        if (view != null) view.setData(data);
    }

    private Display findCover() {
        for (Display d : displayManager.getDisplays()) {
            if (CoverGeometry.isCoverDisplay(d)) return d;
        }
        return null;
    }

    private void refresh() {
        try {
            Display cover = findCover();
            boolean show = cover != null
                    && cover.getState() == Display.STATE_ON
                    && (cover.getRotation() == Surface.ROTATION_0 || cover.getRotation() == Surface.ROTATION_180);
            if (!show) {
                detach();
                return;
            }
            if (view != null && attachedDisplayId == cover.getDisplayId() && attachedRotation == cover.getRotation()) return;
            detach();
            attach(cover);
        } catch (RuntimeException e) {
            Log.e(TAG, "refresh failed", e);
            detach();
        }
    }

    private void attach(Display cover) {
        Context windowContext = appContext.createDisplayContext(cover)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        WindowManager wm = windowContext.getSystemService(WindowManager.class);
        if (wm == null) return;

        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                CoverGeometry.WINDOW_RIGHT - CoverGeometry.WINDOW_LEFT,
                CoverGeometry.WINDOW_BOTTOM - CoverGeometry.WINDOW_TOP,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        int rotation = cover.getRotation();
        Rect window = windowRect(rotation);
        p.x = window.left;
        p.y = window.top;
        // 镜头所在的整块都被系统声明为挖孔，必须允许画进挖孔区
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setFitInsetsTypes(0);
        // 不要加 FLAG_LAYOUT_NO_LIMITS：实测 HyperOS 会给带这个标志的外屏悬浮窗套 0.8× 缩放兼容
        // （mGlobalScale=0.8，2026-11-28），整条药丸会缩到左侧核心区里。

        PillView next = new PillView(windowContext);
        next.setInverted(rotation == Surface.ROTATION_180);
        next.setConfig(config, lightWallpaper());
        if (latest != null) next.setData(latest);
        if (config.wallpaper == PillConfig.Wallpaper.AUTO) {
            // 窗口加上后才有图层可排除，稍后再开始取样
            main.postDelayed(() -> { if (view == next) sampler.start(next, window); }, 500);
        }
        wm.addView(next, p);
        windowManager = wm;
        view = next;
        attachedDisplayId = cover.getDisplayId();
        attachedRotation = rotation;
        Log.i(TAG, "attached to display " + attachedDisplayId);
    }

    /** 药丸窗口在屏幕上的位置：正握在右下，倒置（镜头转到左上）在左上。大小相同。 */
    private static Rect windowRect(int rotation) {
        int w = CoverGeometry.WINDOW_RIGHT - CoverGeometry.WINDOW_LEFT;
        int h = CoverGeometry.WINDOW_BOTTOM - CoverGeometry.WINDOW_TOP;
        if (rotation == Surface.ROTATION_180) {
            return new Rect(CoverGeometry.INVERTED_WINDOW_LEFT, CoverGeometry.INVERTED_WINDOW_TOP,
                    CoverGeometry.INVERTED_WINDOW_LEFT + w, CoverGeometry.INVERTED_WINDOW_TOP + h);
        }
        return new Rect(CoverGeometry.WINDOW_LEFT, CoverGeometry.WINDOW_TOP, CoverGeometry.WINDOW_RIGHT, CoverGeometry.WINDOW_BOTTOM);
    }

    private void detach() {
        sampler.stop();
        if (view == null) return;
        try {
            windowManager.removeViewImmediate(view);
        } catch (RuntimeException ignored) {
            // 窗口可能已随显示器一起被系统移除
        }
        Log.i(TAG, "detached from display " + attachedDisplayId);
        view = null;
        windowManager = null;
        attachedDisplayId = Display.INVALID_DISPLAY;
    }
}
