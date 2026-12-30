package com.moore.dashboard;

import org.json.JSONArray;
import org.json.JSONException;

/** Battery time left from the last hours of this discharge, for phones that give no estimate of their own. */
final class Drain {
    private Drain() {}

    /** The log holds [time, percent] each time the percent changes. It starts again after a charge. */
    static JSONArray add(JSONArray old, long now, int pct) throws JSONException {
        JSONArray log = new JSONArray();
        int last = -1;
        for (int i = 0; old != null && i < old.length(); i++) {
            JSONArray e = old.getJSONArray(i);
            if (now - e.getLong(0) > 6 * 3600000L && i < old.length() - 1) continue;
            log.put(e);
            last = e.getInt(1);
        }
        if (last >= 0 && pct > last) log = new JSONArray();
        if (last != pct) log.put(new JSONArray().put(now).put(pct));
        return log;
    }

    /** -1 until the battery has gone down 3% over at least 20 minutes. */
    static long left(JSONArray log, long now, int pct) throws JSONException {
        if (log.length() < 2) return -1;
        JSONArray first = log.getJSONArray(0);
        long time = now - first.getLong(0);
        int used = first.getInt(1) - pct;
        return used < 3 || time < 20 * 60000L ? -1 : Math.min(time / used * pct, 7 * 24 * 3600000L);
    }
}
