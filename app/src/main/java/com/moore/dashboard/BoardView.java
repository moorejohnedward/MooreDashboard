package com.moore.dashboard;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;
import java.time.Instant;
import java.time.ZoneId;

/** The board inside the app. */
final class BoardView extends View {
    V v = new V();

    BoardView(Context c) {
        super(c);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Math.round(width * 1.02f));
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.currentTimeMillis();
        String[] times = new String[6];
        for (int i = 0; i < 6; i++) times[i] = Words.time(now, ZoneId.of(Board.ZONE_IDS[i]));
        Board.draw(new AndroidPen(c), getWidth(), getHeight(), v, times);
        postInvalidateDelayed(1000 - Instant.now().toEpochMilli() % 1000 + 5);
    }
}
