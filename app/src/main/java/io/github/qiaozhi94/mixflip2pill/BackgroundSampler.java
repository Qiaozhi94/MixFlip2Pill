package io.github.qiaozhi94.mixflip2pill;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.SurfaceControl;
import android.view.View;
import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * 取样药丸下方实际显示内容的亮度，决定用深色还是浅色那一套配色（壁纸深浅设为「自动」时）。
 *
 * <p>外屏桌面用的不一定是系统主壁纸，打开应用时右列显示的又是应用的信箱底色，所以不看壁纸，
 * 直接截屏：经 {@code IWindowManager.captureDisplay} 截右列下半部分的小图（缩到 5%），
 * 截图时排除药丸自己的图层，取平均亮度。带回差，避免在中间亮度上来回切换。
 * 系统界面进程有截屏权限。截屏接口是隐藏 API（Android 17：{@code android.window.ScreenCaptureInternal}），经反射调用。
 */
final class BackgroundSampler {
    private static final String TAG = "MF2P.Sampler";
    private static final long PERIOD_MS = 3000;
    private static final float TO_LIGHT = 0.62f;
    private static final float TO_DARK = 0.50f;
    /** 取样区域：药丸窗口所在的那一块（正握右下、倒置左上）。 */
    private volatile Rect area = new Rect(CoverGeometry.WINDOW_LEFT, CoverGeometry.WINDOW_TOP,
            CoverGeometry.WIDTH, CoverGeometry.HEIGHT);

    private final Handler main;
    private final Consumer<Boolean> onChange;
    private HandlerThread thread;
    private Handler worker;
    private View overlay;
    private Boolean light;
    private boolean failedOnce;

    BackgroundSampler(Handler main, Consumer<Boolean> onChange) {
        this.main = main;
        this.onChange = onChange;
    }

    /** 开始周期取样；overlay 是药丸视图，用来在截图里排除它自己。 */
    void start(View overlay, Rect window) {
        this.overlay = overlay;
        this.area = new Rect(window);
        if (thread == null) {
            thread = new HandlerThread("MF2P-sampler");
            thread.start();
            worker = new Handler(thread.getLooper());
        }
        worker.removeCallbacksAndMessages(null);
        worker.post(this::tick);
    }

    void stop() {
        if (worker != null) worker.removeCallbacksAndMessages(null);
        overlay = null;
    }

    private void tick() {
        View v = overlay;
        if (v == null) return;
        try {
            Float luminance = sample(v);
            if (luminance != null) {
                boolean next = light == null ? luminance >= (TO_LIGHT + TO_DARK) / 2
                        : light ? luminance >= TO_DARK : luminance >= TO_LIGHT;
                if (light == null || next != light) {
                    light = next;
                    Log.i(TAG, "background luminance " + luminance + " -> " + (next ? "light" : "dark"));
                    main.post(() -> onChange.accept(next));
                }
            }
        } catch (Throwable t) {
            if (!failedOnce) {
                failedOnce = true;
                Log.w(TAG, "background sampling failed, keeping current palette", t);
            }
        }
        if (overlay != null) worker.postDelayed(this::tick, PERIOD_MS);
    }

    private Float sample(View overlay) throws ReflectiveOperationException {
        Object root = View.class.getMethod("getViewRootImpl").invoke(overlay);
        if (root == null) return null;
        SurfaceControl own = (SurfaceControl) root.getClass().getMethod("getSurfaceControl").invoke(root);
        int displayId = overlay.getDisplay() == null ? 0 : overlay.getDisplay().getDisplayId();

        Class<?> builderClass = Class.forName("android.window.ScreenCaptureInternal$CaptureArgs$Builder");
        Object builder = builderClass.getDeclaredConstructor().newInstance();
        builderClass.getMethod("setSourceCrop", Rect.class).invoke(builder, area);
        builderClass.getMethod("setFrameScale", float.class).invoke(builder, 0.05f);
        if (own != null && own.isValid()) {
            builderClass.getMethod("setExcludeLayers", SurfaceControl[].class).invoke(builder, (Object) new SurfaceControl[]{own});
        }
        Object args = builderClass.getMethod("build").invoke(builder);

        Class<?> capture = Class.forName("android.window.ScreenCaptureInternal");
        Object listener = capture.getMethod("createSyncCaptureListener").invoke(null);
        Object wm = Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowManagerService").invoke(null);
        Method captureDisplay = null;
        for (Method m : wm.getClass().getMethods()) {
            if (m.getName().equals("captureDisplay") && m.getParameterCount() == 3) captureDisplay = m;
        }
        if (captureDisplay == null) return null;
        captureDisplay.invoke(wm, displayId, args, listener);
        Object buffer = listener.getClass().getMethod("getBuffer").invoke(listener);
        if (buffer == null) return null;
        Bitmap hw = (Bitmap) buffer.getClass().getMethod("asBitmap").invoke(buffer);
        if (hw == null) return null;
        Bitmap bmp = hw.copy(Bitmap.Config.ARGB_8888, false);
        hw.recycle();
        try {
            return averageLuminance(bmp);
        } finally {
            bmp.recycle();
        }
    }

    /** 相对亮度（0–1）的平均值，跳过完全透明的像素（屏幕外、圆角）。 */
    static float averageLuminance(Bitmap bmp) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        return averageLuminance(px);
    }

    static float averageLuminance(int[] px) {
        double sum = 0;
        int n = 0;
        for (int c : px) {
            if ((c >>> 24) < 16) continue;
            sum += (0.2126 * ((c >> 16) & 0xFF) + 0.7152 * ((c >> 8) & 0xFF) + 0.0722 * (c & 0xFF)) / 255.0;
            n++;
        }
        return n == 0 ? 0f : (float) (sum / n);
    }
}
