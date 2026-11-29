package io.github.qiaozhi94.mixflip2pill;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** 设置页用到的线条图标，按 24 × 24 网格用代码画，避免引入图标资源。 */
final class Icons extends Drawable {
    enum Kind {
        HOME, PILL, SPARKLE, SHIELD, FULLSCREEN, GRID, KEYBOARD, LAYERS, LINK, INFO, RESTORE,
        TERMINAL, DOC, PALETTE, TEXT, BACK, ROTATE, FOLD, GESTURE, CAMERA, LOCK, CARD, CHEVRON
    }

    private final Kind kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    Icons(Kind kind, int color) {
        this.kind = kind;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    public void draw(Canvas c) {
        float s = Math.min(getBounds().width(), getBounds().height()) / 24f;
        c.save();
        c.translate(getBounds().left + (getBounds().width() - 24 * s) / 2, getBounds().top + (getBounds().height() - 24 * s) / 2);
        c.scale(s, s);
        path.rewind();
        switch (kind) {
            case HOME -> {
                path.moveTo(4, 11); path.lineTo(12, 4); path.lineTo(20, 11); path.lineTo(20, 20);
                path.lineTo(4, 20); path.close();
                c.drawPath(path, p);
            }
            case PILL -> {
                r.set(7, 2.5f, 17, 21.5f); c.drawRoundRect(r, 5, 5, p);
                c.drawCircle(12, 8, 2.6f, p); c.drawCircle(12, 16, 2.6f, p);
            }
            case SPARKLE -> {
                path.moveTo(12, 3); path.quadTo(13, 11, 21, 12); path.quadTo(13, 13, 12, 21);
                path.quadTo(11, 13, 3, 12); path.quadTo(11, 11, 12, 3); path.close();
                c.drawPath(path, p);
            }
            case SHIELD -> {
                path.moveTo(12, 3); path.lineTo(19, 6); path.lineTo(19, 11); path.quadTo(19, 18, 12, 21);
                path.quadTo(5, 18, 5, 11); path.lineTo(5, 6); path.close();
                c.drawPath(path, p);
                path.rewind(); path.moveTo(9, 12); path.lineTo(11, 14); path.lineTo(15, 10);
                c.drawPath(path, p);
            }
            case FULLSCREEN -> {
                path.moveTo(4, 9); path.lineTo(4, 4); path.lineTo(9, 4);
                path.moveTo(15, 4); path.lineTo(20, 4); path.lineTo(20, 9);
                path.moveTo(20, 15); path.lineTo(20, 20); path.lineTo(15, 20);
                path.moveTo(9, 20); path.lineTo(4, 20); path.lineTo(4, 15);
                c.drawPath(path, p);
            }
            case GRID -> {
                for (int i = 0; i < 4; i++) {
                    float x = 4 + (i % 2) * 9, y = 4 + (i / 2) * 9;
                    r.set(x, y, x + 7, y + 7); c.drawRoundRect(r, 2.5f, 2.5f, p);
                }
            }
            case KEYBOARD -> {
                r.set(3, 6, 21, 18); c.drawRoundRect(r, 2.5f, 2.5f, p);
                for (int i = 0; i < 4; i++) c.drawPoint(7 + i * 3.4f, 10, p);
                for (int i = 0; i < 4; i++) c.drawPoint(7 + i * 3.4f, 13, p);
                c.drawLine(9, 15.5f, 15, 15.5f, p);
            }
            case LAYERS -> {
                path.moveTo(12, 4); path.lineTo(20, 8.5f); path.lineTo(12, 13); path.lineTo(4, 8.5f); path.close();
                path.moveTo(4, 12.5f); path.lineTo(12, 17); path.lineTo(20, 12.5f);
                path.moveTo(4, 16); path.lineTo(12, 20.5f); path.lineTo(20, 16);
                c.drawPath(path, p);
            }
            case LINK -> {
                c.save(); c.rotate(-45, 12, 12);
                r.set(3, 9, 12.5f, 15); c.drawRoundRect(r, 3, 3, p);
                r.set(11.5f, 9, 21, 15); c.drawRoundRect(r, 3, 3, p);
                c.restore();
            }
            case INFO -> {
                c.drawCircle(12, 12, 9, p); c.drawLine(12, 11, 12, 16.5f, p); c.drawPoint(12, 7.8f, p);
            }
            case RESTORE -> {
                r.set(5, 5, 19, 19); c.drawArc(r, -60, 300, false, p);
                path.moveTo(12, 2.5f); path.lineTo(12, 7); path.lineTo(16, 5);
                c.drawPath(path, p);
            }
            case TERMINAL -> {
                r.set(3, 5, 21, 19); c.drawRoundRect(r, 2.5f, 2.5f, p);
                path.moveTo(7, 9.5f); path.lineTo(10, 12); path.lineTo(7, 14.5f);
                c.drawPath(path, p); c.drawLine(12, 15, 16, 15, p);
            }
            case DOC -> {
                r.set(5, 3, 19, 21); c.drawRoundRect(r, 2.5f, 2.5f, p);
                c.drawLine(9, 8, 15, 8, p); c.drawLine(9, 12, 15, 12, p); c.drawLine(9, 16, 13, 16, p);
            }
            case PALETTE -> {
                c.drawCircle(12, 12, 9, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(8.5f, 9.5f, 1.4f, p); c.drawCircle(12, 7.5f, 1.4f, p); c.drawCircle(15.5f, 9.5f, 1.4f, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawCircle(13.5f, 15.5f, 2, p);
            }
            case TEXT -> {
                c.drawLine(5, 6, 19, 6, p); c.drawLine(12, 6, 12, 19, p);
            }
            case BACK -> {
                path.moveTo(15, 5); path.lineTo(8, 12); path.lineTo(15, 19);
                c.drawPath(path, p);
            }
            case CHEVRON -> {
                path.moveTo(9, 6); path.lineTo(15, 12); path.lineTo(9, 18);
                c.drawPath(path, p);
            }
            case ROTATE -> {
                r.set(4, 4, 20, 20); c.drawArc(r, 200, 280, false, p);
                path.moveTo(4, 5); path.lineTo(4.5f, 10); path.lineTo(9.5f, 9);
                c.drawPath(path, p);
            }
            case FOLD -> {
                r.set(6, 3, 18, 21); c.drawRoundRect(r, 2.5f, 2.5f, p); c.drawLine(6, 12, 18, 12, p);
            }
            case GESTURE -> {
                path.moveTo(4, 8); path.lineTo(20, 8);
                path.moveTo(9, 4); path.lineTo(9, 20);
                c.drawPath(path, p);
                path.rewind(); path.moveTo(14, 12); path.lineTo(14, 18); path.moveTo(11.5f, 15.5f);
                path.lineTo(14, 18); path.lineTo(16.5f, 15.5f);
                c.drawPath(path, p);
            }
            case CAMERA -> {
                r.set(3, 7, 21, 19); c.drawRoundRect(r, 2.5f, 2.5f, p);
                c.drawCircle(12, 13, 3.5f, p); c.drawLine(8, 7, 9.5f, 4.5f, p); c.drawLine(9.5f, 4.5f, 14.5f, 4.5f, p);
                c.drawLine(14.5f, 4.5f, 16, 7, p);
            }
            case LOCK -> {
                r.set(5, 10, 19, 20); c.drawRoundRect(r, 2.5f, 2.5f, p);
                r.set(8, 4, 16, 14); c.drawArc(r, 180, 180, false, p);
                c.drawLine(8, 9, 8, 10, p); c.drawLine(16, 9, 16, 10, p);
            }
            case CARD -> {
                r.set(4, 4, 20, 20); c.drawRoundRect(r, 4, 4, p); c.drawLine(4, 9, 20, 9, p);
            }
        }
        c.restore();
    }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
