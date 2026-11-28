package io.github.qiaozhi94.mixflip2pill;

import android.view.Display;

/**
 * 外屏几何常量。坐标为外屏物理像素，竖向正握，原点左上。
 * 数值的唯一来源是 docs/measurements.md，改这里之前先改文档。
 */
final class CoverGeometry {
    /** 外屏物理分辨率。 */
    static final int WIDTH = 1208;
    static final int HEIGHT = 1392;

    /**
     * 两颗镜头在屏幕上的开孔（亮像素消失处）：圆心与半径。
     * 2026-11-29 在外屏画刻度尺后实拍拟合，约 ±2 px；开孔与屏幕齐平，不受拍摄角度影响。
     */
    static final float TOP_LENS_X = 1009f;
    static final float TOP_LENS_Y = 834f;
    static final float BOTTOM_LENS_X = 1009f;
    static final float BOTTOM_LENS_Y = 1194f;
    static final float LENS_RADIUS = 170f;

    /** 药丸线：中心线 x、半径（线中心离开孔边 12 px）、线宽。 */
    static final float AXIS_X = 1009f;
    static final float PILL_RADIUS = 182f;
    static final float PILL_STROKE = 7f;

    /** 悬浮窗覆盖的区域：药丸外留出余量，避免描边被窗口边界裁掉。 */
    static final int WINDOW_LEFT = 810;
    static final int WINDOW_TOP = 620;
    static final int WINDOW_RIGHT = WIDTH;
    static final int WINDOW_BOTTOM = HEIGHT;

    private CoverGeometry() {}

    /** 外屏的物理分辨率是 1208 × 1392（横竖任一方向），内屏是 1224 × 2912。 */
    static boolean isCoverDisplay(Display display) {
        if (display == null) return false;
        Display.Mode mode = display.getMode();
        if (mode == null) return false;
        int w = mode.getPhysicalWidth();
        int h = mode.getPhysicalHeight();
        return (w == WIDTH && h == HEIGHT) || (w == HEIGHT && h == WIDTH);
    }
}
