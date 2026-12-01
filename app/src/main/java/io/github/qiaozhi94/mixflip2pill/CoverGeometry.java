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
    /** 两颗镜头之间的中线 y（左中文字和竖条三角的中心）。 */
    static final float WAIST_Y = (TOP_LENS_Y + BOTTOM_LENS_Y) / 2f;

    /** 竖条三角：每边根数、最靠中间一根离中心线的距离、间距、宽度；上下端离开孔 12 px。 */
    static final int BARS_PER_SIDE = 8;
    static final float BAR_FIRST_DX = 46f;
    /** 14 px（原 15）：最外一根收到 x 865，给左中的字往右挪留出位置。 */
    static final float BAR_SPACING = 14f;
    static final float BAR_WIDTH = 8f;
    static final float BAR_BOUND_RADIUS = LENS_RADIUS + 12f;

    /** 三处文字：两角弧形字的中心半径（药丸线外 10 px）、最大宽度；字号见 PillConfig。 */
    static final float TEXT_RADIUS = PILL_RADIUS + 10f;
    static final float TOP_LEFT_MAX_WIDTH = 150f;
    static final float MIDDLE_LEFT_MAX_WIDTH = 150f;
    static final float BOTTOM_LEFT_MAX_WIDTH = 130f;
    /**
     * 左中竖排字的中心相对左直边（x 827）往药丸内侧挪的距离。居中在线上时字的外缘约 x 812，
     * 离左边应用内容（x 810 以内）只有 2 px；挪 11 px 后中心 x 838，离应用约 13 px、离最外一根竖条约 8 px。
     */
    static final float MIDDLE_TEXT_INSET = 11f;

    /** 悬浮窗覆盖的区域：药丸外留出余量，避免描边被窗口边界裁掉。 */
    static final int WINDOW_LEFT = 810;
    static final int WINDOW_TOP = 620;
    static final int WINDOW_RIGHT = WIDTH;
    static final int WINDOW_BOTTOM = HEIGHT;

    /**
     * 倒置握持（ROTATION_180）：镜头在左上。线条按正握的画法左右镜像、再上移 {@link #INVERT_DY}，
     * 正好对上倒置后的镜头（上镜头 y 834 → 198）；药丸窗口在左上，大小与正握相同。
     */
    static final float INVERT_DY = TOP_LENS_Y - (HEIGHT - BOTTOM_LENS_Y);
    static final int INVERTED_WINDOW_LEFT = WIDTH - WINDOW_RIGHT;
    static final int INVERTED_WINDOW_TOP = 0;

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
