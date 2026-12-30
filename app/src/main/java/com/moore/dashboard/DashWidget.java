package com.moore.dashboard;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.time.ZoneId;

/** The Home screen widget: the board as a picture, with 6 live clocks and the tap areas over it. */
public class DashWidget extends AppWidgetProvider {
    static final String REFRESH = "com.moore.dashboard.REFRESH", SPEED = "com.moore.dashboard.SPEED";
    private static final int[] CLOCKS = {R.id.clock0, R.id.clock1, R.id.clock2, R.id.clock3, R.id.clock4, R.id.clock5};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c, m, id);
        UpdateJob.keepRunning(c);
        UpdateJob.now(c, UpdateJob.NORMAL);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        draw(c, m, id);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (REFRESH.equals(a) || SPEED.equals(a)) {
            if (SPEED.equals(a)) Store.put(c, "testing", true);
            Store.put(c, "busyAt", System.currentTimeMillis());
            drawAll(c);
            UpdateJob.now(c, SPEED.equals(a) ? UpdateJob.SPEED : UpdateJob.ALL);
        } else {
            super.onReceive(c, i);
        }
    }

    static void drawAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, DashWidget.class))) draw(c, m, id);
    }

    private static void draw(Context c, AppWidgetManager m, int id) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        Bundle o = m.getAppWidgetOptions(id);
        boolean wide = dm.widthPixels > dm.heightPixels;
        int wdp = o.getInt(wide ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), hdp = o.getInt(wide ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (wdp <= 0) wdp = 370;
        if (hdp <= 0) hdp = 370;
        float w = wdp * dm.density, h = hdp * dm.density;
        // Android refuses pictures that hold more than 1.5 screens.
        double scale = Math.min(1, Math.sqrt(1.1 * dm.widthPixels * dm.heightPixels / (w * h)));
        scale = Math.min(scale, 1400 / w);
        int pw = Math.max(1, (int) (w * scale)), ph = Math.max(1, (int) (h * scale));
        Bitmap b = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        V v = Words.view(Store.read(c), System.currentTimeMillis(), ZoneId.systemDefault());
        Board.draw(new AndroidPen(new Canvas(b)), pw, ph, v, null);

        RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.widget);
        r.setImageViewBitmap(R.id.board, b);
        r.setContentDescription(R.id.board, MainActivity.spoken(v));
        for (int k : CLOCKS) r.setTextViewTextSize(k, TypedValue.COMPLEX_UNIT_PX, Board.clockSize(w, h));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), flags());
        r.setOnClickPendingIntent(R.id.board, open);
        r.setOnClickPendingIntent(R.id.tapRefresh, tap(c, REFRESH, 1));
        r.setOnClickPendingIntent(R.id.tapSpeed, tap(c, SPEED, 2));
        r.setOnClickPendingIntent(R.id.tapWarn, web(c, MainActivity.warnUrl(c), 3));
        r.setOnClickPendingIntent(R.id.tapVolcano, web(c, MainActivity.VOLCANO_URL, 4));
        r.setOnClickPendingIntent(R.id.tapOcean, web(c, MainActivity.OCEAN_URL, 5));
        m.updateAppWidget(id, r);
    }

    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }

    private static PendingIntent tap(Context c, String action, int code) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, DashWidget.class).setAction(action).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), flags());
    }

    private static PendingIntent web(Context c, String url, int code) {
        return PendingIntent.getActivity(c, code, new Intent(Intent.ACTION_VIEW, Uri.parse(url)), flags());
    }
}
