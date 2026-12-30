package com.moore.dashboard;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** The board full size, with setup below it. */
public class MainActivity extends Activity {
    static final String VOLCANO_URL = "https://www.usgs.gov/volcanoes/kilauea/volcano-updates", OCEAN_URL = "https://www.weather.gov/hfo/SRF";
    private static final int LOCATION = 1, ALWAYS = 2, HEALTH = 3, NOTES = 4;

    private BoardView board;
    private TextView setup, live, updates, status;
    private Release found;
    private boolean checking;
    private boolean chain;
    private final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            fill();
        }
    };

    static String warnUrl(Context c) {
        JSONObject e = Store.read(c).optJSONObject("elevation");
        double lat = e == null ? Feeds.KONA_LAT : e.optDouble("lat", Feeds.KONA_LAT), lon = e == null ? Feeds.KONA_LON : e.optDouble("lon", Feeds.KONA_LON);
        return String.format(java.util.Locale.US, "https://forecast.weather.gov/MapClick.php?lat=%.2f&lon=%.2f", lat, lon);
    }

    static String spoken(V v) {
        return "Temperature " + v.temp + ", " + v.sky + ". Humidity " + v.humidity + ". Wind " + v.windDir + " " + v.wind + ". Warnings: " + v.warn + ". Volcano: " + v.volcano + " " + v.volcanoText + ". Waves " + v.waves + " " + v.wavePeriod + ", ocean temperature " + v.seaTemp
                + ". Sunrise " + v.sunrise + ", sunset " + v.sunset + ". Elevation " + v.elevation + ". Steps " + v.steps + ". Heart " + v.heart + ". " + v.netKind + " " + v.netName + " " + v.speed + ". Battery " + v.batterySub + ", " + v.battery;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(8);
        col.setPadding(pad, pad, pad, dp(32));
        board = new BoardView(this);
        board.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_UP) tapped(e.getX() / view.getWidth(), 100 * e.getY() / view.getHeight());
                return true;
            }
        });
        col.addView(board);
        setup = button(col, "", Board.AMBER, new Runnable() {
            @Override
            public void run() {
                chain = true;
                next();
            }
        });
        button(col, "REFRESH EVERYTHING", Board.CYAN, new Runnable() {
            @Override
            public void run() {
                update(true);
            }
        });
        button(col, "TEST CONNECTION SPEED", Board.CYAN, new Runnable() {
            @Override
            public void run() {
                speed();
            }
        });
        button(col, "ADD TO HOME SCREEN", Board.LIME, new Runnable() {
            @Override
            public void run() {
                pin();
            }
        });
        live = button(col, "", Board.LIME, new Runnable() {
            @Override
            public void run() {
                toggleLive();
            }
        });
        updates = button(col, "", Board.AMBER, new Runnable() {
            @Override
            public void run() {
                if (found == null) checkForUpdates();
                else installUpdate();
            }
        });
        updates.setText("CHECK FOR UPDATES (VERSION " + version() + ")");
        status = new TextView(this);
        status.setTextColor(Board.SOFT);
        status.setTextSize(15);
        status.setPadding(dp(8), dp(16), dp(8), 0);
        col.addView(status);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Board.GROUND);
        scroll.setFitsSystemWindows(true);
        scroll.addView(col);
        setContentView(scroll);
        UpdateJob.keepRunning(this);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView button(LinearLayout col, String text, int color, final Runnable run) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(17);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(52));
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        t.setBackgroundResource(R.drawable.button);
        t.setClickable(true);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                run.run();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        col.addView(t, lp);
        return t;
    }

    /** x from 0 to 1, y in the board's shares of 100. */
    private void tapped(float x, float y) {
        float top = Board.HEAD + Board.WEATHER + Board.CLOCK_LABEL + Board.CLOCK_TIME;
        if (y < Board.HEAD) update(true);
        else if (y > top && y < top + Board.WARN) web(warnUrl(this));
        else if (y > top && y < top + Board.WARN + Board.UPPER) {
            if (x < 0.75f) web(x < 0.25f ? VOLCANO_URL : OCEAN_URL);
        } else if (y > 100 - Board.LOWER && x > Board.NET_FROM && x < Board.NET_TO) speed();
    }

    private void web(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException e) {
            toast("No browser found");
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter f = new IntentFilter(Updater.CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                Context.class.getMethod("registerReceiver", BroadcastReceiver.class, IntentFilter.class, int.class).invoke(this, changed, f, 4);   // 4: RECEIVER_NOT_EXPORTED
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        } else {
            registerReceiver(changed, f);
        }
        if (Store.live(this)) startLive();
        fill();
        update(false);
    }

    @Override
    protected void onPause() {
        unregisterReceiver(changed);
        super.onPause();
    }

    private void fill() {
        board.v = Words.view(Store.read(this), System.currentTimeMillis(), ZoneId.systemDefault());
        board.setContentDescription(spoken(board.v));
        board.invalidate();
        List<String> miss = missing();
        setup.setVisibility(miss.isEmpty() ? View.GONE : View.VISIBLE);
        setup.setText("FINISH SETUP (" + miss.size() + " LEFT)");
        live.setText(Store.live(this) ? "LIVE MODE: ON" : "LIVE MODE: OFF");
        StringBuilder s = new StringBuilder();
        if (!miss.isEmpty()) {
            s.append("Still needed:\n");
            for (String m : miss) s.append("\u2022 ").append(m).append('\n');
            s.append('\n');
        }
        s.append("The widget updates about every 15 minutes, and when you tap its top line. Live mode updates it each minute while the screen is on, and uses more battery.\n\n")
                .append("Elevation: USGS is the surveyed ground height at your spot. GPS is used when you are offline, with its margin of error, such as \u00B133 FT.\n\nSpeed: LINK is the speed between the phone and the Wi-Fi router. Tap the box to test the real internet speed.\n\n")
                .append("Steps and heart rate: in Samsung Health, open Settings, then Health Connect, and allow steps and heart rate. Heart rate is the last reading the watch synced, not a live pulse.\n\n")
                .append("A speed test uses up to 30 MB of data.\n\n")
                .append("Your position goes only to the weather, ocean and elevation services that need it (Open-Meteo, the National Weather Service, USGS) and to your phone's own place-name lookup. Steps and heart rate stay on this phone.");
        status.setText(s);
    }

    // ---- setup ----

    private List<String> missing() {
        List<String> m = new ArrayList<>();
        if (!Phone.has(this, Phone.FINE)) m.add("Precise location (elevation, weather here, Wi-Fi name)");
        if (Build.VERSION.SDK_INT >= 29 && !Phone.has(this, Phone.BACKGROUND)) m.add("Location \"Allow all the time\" (so the widget updates by itself)");
        if (Build.VERSION.SDK_INT >= 34 && !(Phone.has(this, Health.STEPS) && Phone.has(this, Health.HEART))) m.add("Steps and heart rate in Health Connect");
        return m;
    }

    private void next() {
        if (!Phone.has(this, Phone.FINE)) {
            requestPermissions(new String[] {Phone.FINE, "android.permission.ACCESS_COARSE_LOCATION"}, LOCATION);
        } else if (Build.VERSION.SDK_INT >= 29 && !Phone.has(this, Phone.BACKGROUND)) {
            toast("Choose \"Allow all the time\"");
            requestPermissions(new String[] {Phone.BACKGROUND}, ALWAYS);
        } else {
            health();
        }
    }

    private void health() {
        if (Build.VERSION.SDK_INT >= 34 && !(Phone.has(this, Health.STEPS) && Phone.has(this, Health.HEART))) requestPermissions(new String[] {Health.STEPS, Health.HEART, Health.BACKGROUND}, HEALTH);
        else update(true);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        fill();
        if (code == NOTES) {
            startLive();
            return;
        }
        if (!chain) return;
        boolean ok = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (code == LOCATION && ok) {
            next();
        } else if (code == LOCATION || code == ALWAYS) {
            health();
        } else {
            chain = false;
            if (!ok) {
                toast("If no question came up, allow it under Permissions here");
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            }
            update(true);
        }
    }

    // ---- work ----

    private void update(final boolean all) {
        if (all) Store.put(this, "busyAt", System.currentTimeMillis());
        fill();
        final Context app = getApplicationContext();
        new Thread("refresh") {
            @Override
            public void run() {
                Updater.run(app, all);
            }
        }.start();
    }

    private void speed() {
        final Context app = getApplicationContext();
        new Thread("speed") {
            @Override
            public void run() {
                JSONObject s = Store.read(app);
                if (!s.optBoolean("testing") || System.currentTimeMillis() - s.optLong("busyAt") > 60000) Updater.speed(app);
            }
        }.start();
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "0";
        }
    }

    private void checkForUpdates() {
        if (checking) return;
        checking = true;
        updates.setText("CHECKING...");
        new Thread("check") {
            @Override
            public void run() {
                Release r = null;
                String say;
                try {
                    r = Release.parse(Feeds.get(Release.LATEST, 12000));
                    if (Release.newer(r.version, version())) {
                        say = "DOWNLOAD AND INSTALL VERSION " + r.version;
                    } else {
                        r = null;
                        say = "UP TO DATE (VERSION " + version() + ")";
                    }
                } catch (Exception e) {
                    r = null;
                    say = "HTTP 404".equals(e.getMessage()) ? "NO UPDATES PUBLISHED YET" : "COULD NOT CHECK. TAP TO RETRY";
                }
                done(r, say);
            }
        }.start();
    }

    private void installUpdate() {
        if (checking) return;
        try {
            if (!(Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(getPackageManager())) {
                toast("Allow Moore Dashboard to install its updates, then come back and tap again");
                startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES", Uri.parse("package:" + getPackageName())));
                return;
            }
        } catch (Exception e) {
            // Android then says no by itself
        }
        checking = true;
        updates.setText("DOWNLOADING...");
        final Release r = found;
        new Thread("download") {
            @Override
            public void run() {
                String say = "DOWNLOAD AND INSTALL VERSION " + r.version;
                try {
                    Installer.install(getApplicationContext(), r.url);
                } catch (Exception e) {
                    say = "DOWNLOAD FAILED. TAP TO RETRY";
                }
                done(r, say);
            }
        }.start();
    }

    private void done(final Release r, final String say) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                checking = false;
                found = r;
                updates.setText(say);
            }
        });
    }

    private void pin() {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(this);
            if ((Boolean) AppWidgetManager.class.getMethod("requestPinAppWidget", ComponentName.class, Bundle.class, android.app.PendingIntent.class).invoke(m, new ComponentName(this, DashWidget.class), null, null)) return;
        } catch (Exception e) {
            // said below
        }
        toast("Hold an empty spot on the Home screen, tap Widgets, and pick Moore Dashboard");
    }

    private void toggleLive() {
        boolean on = !Store.live(this);
        if (on && !Phone.has(this, Phone.FINE)) {
            toast("Finish setup first: live mode needs location");
            return;
        }
        Store.setLive(this, on);
        if (!on) stopService(new Intent(this, LiveService.class));
        else if (Build.VERSION.SDK_INT >= 33 && !Phone.has(this, "android.permission.POST_NOTIFICATIONS")) requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, NOTES);
        else startLive();
        fill();
    }

    private void startLive() {
        try {
            startService(new Intent(this, LiveService.class));
        } catch (RuntimeException e) {
            toast("Live mode could not start");
        }
    }
}
