package com.moore.dashboard;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

final class AndroidPen implements Pen {
    private final Canvas c;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    AndroidPen(Canvas c) {
        this.c = c;
    }

    private static Path path(float[] a, boolean close) {
        Path p = new Path();
        for (int i = 0; i < a.length; i += 2) {
            if (i == 0) p.moveTo(a[0], a[1]);
            else p.lineTo(a[i], a[i + 1]);
        }
        if (close) p.close();
        return p;
    }

    @Override
    public void fill(float[] xy, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawPath(path(xy, true), paint);
    }

    @Override
    public void stroke(float[] xy, boolean close, float width, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeJoin(Paint.Join.MITER);
        paint.setColor(color);
        c.drawPath(path(xy, close), paint);
    }

    private void font(float size, boolean bold) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        paint.setTextSize(size);
    }

    @Override
    public void text(String s, float x, float y, float size, boolean bold, int align, int color) {
        font(size, bold);
        paint.setColor(color);
        paint.setTextAlign(align == LEFT ? Paint.Align.LEFT : align == RIGHT ? Paint.Align.RIGHT : Paint.Align.CENTER);
        c.drawText(s, x, y, paint);
    }

    @Override
    public float measure(String s, float size, boolean bold) {
        font(size, bold);
        return paint.measureText(s);
    }
}
