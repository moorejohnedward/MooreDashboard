package com.moore.dashboard;

import android.content.Context;
import android.content.Intent;
import android.location.Location;
import org.json.JSONException;
import org.json.JSONObject;

/** Gathers everything and redraws. Call off the main thread. */
final class Updater {
    static final String CHANGED = "com.moore.dashboard.CHANGED";
    private static final long FEEDS_EVERY = 14 * 60000L;

    private Updater() {}

    /** all: ask the weather, alert, volcano and ocean feeds even if they are fresh. */
    static synchronized void run(Context c, boolean all) {
        long now = System.currentTimeMillis();
        try {
            quick(c);
            show(c);
            JSONObject s = Store.read(c);
            Location l = Phone.locate(c, all ? 15000 : 60000, 12000);
            double lat = Feeds.KONA_LAT, lon = Feeds.KONA_LON;
            if (l != null) {
                lat = l.getLatitude();
                lon = l.getLongitude();
                Store.put(c, "elevationNote", null);
                height(c, l, s.optJSONObject("elevation"), now);
                String name = Phone.placeName(c, l);
                if (name != null) Store.put(c, "place", name);
            } else {
                Store.put(c, "elevationNote", Phone.has(c, Phone.FINE) ? "NO GPS FIX" : "SET UP IN APP");
            }
            show(c);
            if (all || now - s.optLong("feedsAt") > FEEDS_EVERY) feeds(c, s, lat, lon, now);
        } catch (JSONException e) {
            // keep the last picture
        } finally {
            if (!Store.read(c).optBoolean("testing")) Store.put(c, "busyAt", 0);
            show(c);
        }
    }

    /** Battery, network and health: no GPS, no internet. */
    static void quick(Context c) throws JSONException {
        long now = System.currentTimeMillis();
        JSONObject s = Store.read(c);
        Store.put(c, "battery", Phone.battery(c, s.optJSONObject("battery"), now));
        Store.put(c, "net", Phone.network(c));
        Store.put(c, "health", Health.read(c, s.optJSONObject("health"), now));
        Store.put(c, "updatedAt", now);
    }

    /** The surveyed ground height at this spot when online, else GPS. */
    private static void height(Context c, Location l, JSONObject old, long now) throws JSONException {
        JSONObject e = null;
        if (old != null && "USGS".equals(old.optString("source")) && now - old.optLong("at") < 6 * 3600000L) {
            float[] moved = new float[1];
            Location.distanceBetween(old.optDouble("lat"), old.optDouble("lon"), l.getLatitude(), l.getLongitude(), moved);
            if (moved[0] < 15) e = old;
        }
        if (e == null && l.getAccuracy() < 100) {
            try {
                e = new JSONObject().put("feet", Feeds.groundFeet(l.getLatitude(), l.getLongitude())).put("source", "USGS");
            } catch (Exception x) {
                // offline, or out at sea
            }
        }
        if (e == null) e = Phone.gpsHeight(c, l);
        if (e == null) return;
        if (e != old) e.put("lat", l.getLatitude()).put("lon", l.getLongitude());
        Store.put(c, "elevation", e.put("at", now - Math.max(0, Phone.age(l))));
    }

    private static void feeds(final Context c, final JSONObject s, final double lat, final double lon, final long now) {
        String[] names = {"weather", "alerts", "volcano", "sea"};
        Thread[] threads = new Thread[names.length];
        final boolean[] any = new boolean[1];
        for (int i = 0; i < names.length; i++) {
            final String name = names[i];
            threads[i] = new Thread() {
                @Override
                public void run() {
                    try {
                        JSONObject v = name.equals("weather") ? Feeds.weather(lat, lon, s.optJSONObject("weather")) : name.equals("alerts") ? Feeds.alerts(lat, lon) : name.equals("volcano") ? Feeds.volcano() : Feeds.sea(lat, lon);
                        Store.put(c, name, v.put("at", now));
                        any[0] = true;
                    } catch (Exception e) {
                        // the last value stays until Words finds it too old
                    }
                }
            };
            threads[i].start();
        }
        for (Thread t : threads) {
            try {
                t.join(40000);
            } catch (InterruptedException e) {
                return;
            }
        }
        if (any[0]) Store.put(c, "feedsAt", now);
    }

    static void speed(Context c) {
        try {
            Store.put(c, "net", Phone.network(c));
            Store.put(c, "testing", true);
            Store.put(c, "busyAt", System.currentTimeMillis());
            show(c);
            JSONObject t = new JSONObject().put("on", Phone.network(c).optString("id"));
            try {
                t.put("mbps", Feeds.speedTest());
            } catch (Exception e) {
                // shown as "no result"
            }
            Store.put(c, "speed", t.put("at", System.currentTimeMillis()));
        } catch (JSONException e) {
            // nothing to save
        } finally {
            Store.put(c, "testing", null);
            Store.put(c, "busyAt", 0);
            show(c);
        }
    }

    static void show(Context c) {
        DashWidget.drawAll(c);
        c.sendBroadcast(new Intent(CHANGED).setPackage(c.getPackageName()));
    }
}
