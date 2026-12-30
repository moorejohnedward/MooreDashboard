package com.moore.dashboard;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** What the phone itself knows: position and height, network, battery. Newer calls go by reflection, so that older phones skip them. */
final class Phone {
    private Phone() {}

    static final String FINE = "android.permission.ACCESS_FINE_LOCATION", BACKGROUND = "android.permission.ACCESS_BACKGROUND_LOCATION";

    static boolean has(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    // ---- position ----

    /** A fix that is new enough, else waits up to waitMs for one. Not on the main thread. null when there is none. */
    static Location locate(Context c, long maxAgeMs, long waitMs) {
        if (!has(c, FINE)) return null;
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        try {
            List<String> on = lm.getProviders(true);
            for (String p : on) best = better(best, lm.getLastKnownLocation(p));
            if (best != null && age(best) < maxAgeMs && best.hasAltitude()) return best;
            final Location[] got = new Location[1];
            final CountDownLatch done = new CountDownLatch(1);
            LocationListener listener = new LocationListener() {
                @Override
                public void onLocationChanged(Location l) {
                    synchronized (got) {
                        got[0] = better(got[0], l);
                    }
                    if (l.hasAltitude() && l.getAccuracy() < 40) done.countDown();
                }

                @Override
                public void onStatusChanged(String p, int s, Bundle b) {}

                @Override
                public void onProviderEnabled(String p) {}

                @Override
                public void onProviderDisabled(String p) {}
            };
            HandlerThread thread = new HandlerThread("fix");
            thread.start();
            boolean asked = false;
            for (String p : new String[] {"fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                if (!on.contains(p)) continue;
                lm.requestLocationUpdates(p, 1000, 0, listener, thread.getLooper());
                asked = true;
            }
            if (asked) done.await(waitMs, TimeUnit.MILLISECONDS);
            lm.removeUpdates(listener);
            thread.quit();
            synchronized (got) {
                best = better(best, got[0]);
            }
        } catch (SecurityException | IllegalArgumentException | InterruptedException e) {
            // the best fix so far has to do
        }
        return best;
    }

    static long age(Location l) {
        return (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1000000;
    }

    private static Location better(Location a, Location b) {
        if (a == null || b == null) return a == null ? b : a;
        long newer = age(a) - age(b);
        if (Math.abs(newer) > 60000) return newer > 0 ? b : a;
        if (a.hasAltitude() != b.hasAltitude()) return a.hasAltitude() ? a : b;
        return b.getAccuracy() < a.getAccuracy() ? b : a;
    }

    /** Height above sea level by GPS: {"feet", "source"}, or null. GPS gives the height over the ellipsoid, which Android 14 converts. */
    static JSONObject gpsHeight(Context c, Location l) {
        if (l == null || !l.hasAltitude()) return null;
        double meters = l.getAltitude();
        boolean sea = false;
        try {
            if (!(Boolean) Location.class.getMethod("hasMslAltitude").invoke(l)) {
                Class<?> k = Class.forName("android.location.altitude.AltitudeConverter");
                k.getMethod("addMslAltitudeToLocation", Context.class, Location.class).invoke(k.getConstructor().newInstance(), c, l);
            }
            meters = (Double) Location.class.getMethod("getMslAltitudeMeters").invoke(l);
            sea = true;
        } catch (Exception | LinkageError e) {
            // before Android 14: the raw height, marked as rough
        }
        String source = sea ? "GPS" : "ROUGH";
        try {
            if ((Boolean) Location.class.getMethod("hasVerticalAccuracy").invoke(l) && sea) source = "\u00B1" + Math.round((Float) Location.class.getMethod("getVerticalAccuracyMeters").invoke(l) * 3.28084) + " FT";
        } catch (Exception | LinkageError e) {
            // no accuracy to tell
        }
        try {
            return new JSONObject().put("feet", meters * 3.28084).put("source", source);
        } catch (JSONException e) {
            return null;
        }
    }

    static String placeName(Context c, Location l) {
        try {
            List<Address> found = new Geocoder(c, Locale.US).getFromLocation(l.getLatitude(), l.getLongitude(), 1);
            if (found == null || found.isEmpty()) return null;
            Address a = found.get(0);
            return a.getLocality() != null ? a.getLocality() : a.getSubLocality() != null ? a.getSubLocality() : a.getSubAdminArea();
        } catch (Exception e) {
            return null;
        }
    }

    // ---- network ----

    /** {"kind", "name", "id", "linkMbps"}. id tells one network from another, so an old speed test never shows for a new network. */
    static JSONObject network(Context c) throws JSONException {
        JSONObject n = new JSONObject();
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network active = cm.getActiveNetwork();
        NetworkCapabilities cap = active == null ? null : cm.getNetworkCapabilities(active);
        if (cap == null) return n.put("kind", "OFFLINE").put("id", "none");
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            n.put("kind", "WI-FI");
            WifiInfo w = ((WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE)).getConnectionInfo();
            String ssid = w == null || w.getSSID() == null ? "" : w.getSSID().replaceAll("^\"|\"$", "");
            if (ssid.isEmpty() || ssid.contains("unknown ssid")) ssid = null;
            n.put("name", ssid != null ? ssid : has(c, FINE) ? "NAME HIDDEN" : "ALLOW LOCATION");
            n.put("id", "wifi:" + ssid);
            if (w != null) {
                int link = w.getLinkSpeed();
                try {
                    int rx = (Integer) WifiInfo.class.getMethod("getRxLinkSpeedMbps").invoke(w);
                    if (rx > 0) link = rx;
                } catch (Exception | LinkageError e) {
                    // before Android 10
                }
                if (link > 0) n.put("linkMbps", link);
            }
            return n;
        }
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
            TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
            String who = tm.getNetworkOperatorName(), type = cellType(tm);
            return n.put("kind", type == null ? "CELL" : type).put("name", who == null || who.isEmpty() ? null : who).put("id", "cell:" + who);
        }
        try {
            if (Build.VERSION.SDK_INT >= 35 && cap.hasTransport(10)) return n.put("kind", "SATELLITE").put("id", "satellite");
        } catch (IllegalArgumentException e) {
            // not known on this phone
        }
        return n.put("kind", cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? "WIRED" : cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? "VPN" : "ONLINE").put("id", "other");
    }

    private static String cellType(TelephonyManager tm) {
        try {
            int t = (Integer) TelephonyManager.class.getMethod("getDataNetworkType").invoke(tm);
            return t == 20 ? "5G" : t == 13 ? "LTE" : null;   // most 5G here runs beside LTE, and Android then reports LTE
        } catch (Exception | LinkageError e) {
            return null;
        }
    }

    // ---- battery ----

    /** {"pct", "charging", "leftMs", "log"}. Time left is Android's own estimate, else worked out from how fast this charge has been going down. */
    static JSONObject battery(Context c, JSONObject old, long now) throws JSONException {
        Intent i = c.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        JSONObject b = new JSONObject().put("at", now);
        if (i == null) return b;
        int pct = Math.round(100f * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)));
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        b.put("pct", pct).put("charging", charging);
        long left = -1;
        JSONArray log = new JSONArray();
        if (charging) {
            try {
                left = (Long) BatteryManager.class.getMethod("computeChargeTimeRemaining").invoke(c.getSystemService(Context.BATTERY_SERVICE));
            } catch (Exception | LinkageError e) {
                // before Android 9
            }
        } else {
            try {
                Object d = PowerManager.class.getMethod("getBatteryDischargePrediction").invoke(c.getSystemService(Context.POWER_SERVICE));
                if (d != null) left = ((java.time.Duration) d).toMillis();
            } catch (Exception | LinkageError e) {
                // before Android 12
            }
            log = Drain.add(old == null ? null : old.optJSONArray("log"), now, pct);
            if (left <= 0) left = Drain.left(log, now, pct);
        }
        return b.put("leftMs", left).put("log", log);
    }
}
