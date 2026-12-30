package com.moore.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import org.json.JSONObject;

/** The last known values, kept on the phone as one JSON object. */
final class Store {
    private static final Object LOCK = new Object();

    private Store() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("board", Context.MODE_PRIVATE);
    }

    static JSONObject read(Context c) {
        synchronized (LOCK) {
            try {
                return new JSONObject(prefs(c).getString("state", "{}"));
            } catch (JSONException e) {
                return new JSONObject();
            }
        }
    }

    /** Saves one value. null removes it. */
    static void put(Context c, String key, Object value) {
        synchronized (LOCK) {
            JSONObject s = read(c);
            try {
                s.put(key, value);
            } catch (JSONException e) {
                return;
            }
            prefs(c).edit().putString("state", s.toString()).commit();
        }
    }

    static boolean live(Context c) {
        return prefs(c).getBoolean("live", false);
    }

    static void setLive(Context c, boolean on) {
        prefs(c).edit().putBoolean("live", on).commit();
    }
}
