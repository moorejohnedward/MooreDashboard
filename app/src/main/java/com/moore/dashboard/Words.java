package com.moore.dashboard;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Turns the saved state into the words on the board. US units and 24-hour time throughout. */
public final class Words {
    private Words() {}

    private static final long HOUR = 3600000L;
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HHmm", Locale.US);
    private static final String[] POINTS = {"N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"};

    static V view(JSONObject s, long now, ZoneId zone) {
        V v = new V();
        v.place = s.optString("place", v.place);
        v.busy = now - s.optLong("busyAt", 0) < 60000;
        if (s.has("updatedAt")) v.updated = time(s.optLong("updatedAt"), zone);

        JSONObject w = fresh(s, "weather", now, 12);
        if (w != null) {
            v.temp = degF(w.optDouble("tempC"));
            v.sky = w.optString("sky", null);
            if (w.has("humidity")) v.humidity = Math.round(w.optDouble("humidity")) + "%";
            if (w.has("windKmh")) v.wind = Math.round(w.optDouble("windKmh") * 0.621371) + " MPH";
            if (w.has("windDeg")) {
                v.windDeg = (float) w.optDouble("windDeg");
                v.windDir = POINTS[Math.round(v.windDeg / 22.5f) % 16];
            }
            if (now - w.optLong("at") > 2 * HOUR) v.stale = "WEATHER AS OF " + time(w.optLong("at"), zone);
        }
        JSONObject sun = s.optJSONObject("weather");
        if (sun != null) {
            long rise = today(sun.optJSONArray("rise"), now, zone), set = today(sun.optJSONArray("set"), now, zone);
            if (rise > 0) v.sunrise = time(rise, zone);
            if (set > 0) v.sunset = time(set, zone);
            if (rise > 0 && set > rise && now >= rise && now <= set) v.sun = (now - rise) / (float) (set - rise);
        }

        JSONObject al = fresh(s, "alerts", now, 3);
        if (al != null) {
            JSONArray list = al.optJSONArray("list");
            List<String> seen = new ArrayList<>();
            v.warnLevel = 0;
            v.warn = "None";
            for (int i = 0; list != null && i < list.length(); i++) {
                JSONObject a = list.optJSONObject(i);
                long end = a.optLong("end");
                if (end > 0 && end < now) continue;
                String event = a.optString("event");
                if (!seen.contains(event)) seen.add(event);
                if (a.optInt("level") > v.warnLevel) {
                    v.warnLevel = a.optInt("level");
                    v.warn = event;
                }
            }
            v.warnMore = Math.max(0, seen.size() - 1);
        }

        JSONObject vol = fresh(s, "volcano", now, 24);
        if (vol != null) {
            v.volcano = vol.optString("name");
            v.volcanoLevel = vol.optInt("level");
            v.volcanoText = new String[] {"Normal", "Advisory", "Watch", "Warning"}[v.volcanoLevel];
        }

        JSONObject sea = fresh(s, "sea", now, 12);
        if (sea != null) {
            v.waves = String.format(Locale.US, "%.1f FT / %d SEC", sea.optDouble("heightM") * 3.28084, Math.round(sea.optDouble("period")));
            if (sea.has("tempC")) v.seaTemp = degF(sea.optDouble("tempC"));
        }

        JSONObject e = fresh(s, "elevation", now, 12);
        if (e != null) {
            v.elevation = String.format(Locale.US, "%,d FT", Math.round(e.optDouble("feet")));
            v.elevationSub = now - e.optLong("at") > HOUR / 2 ? "AT " + time(e.optLong("at"), zone) : e.optString("source", null);
        } else if (s.has("elevationNote")) v.elevationSub = s.optString("elevationNote");

        JSONObject h = s.optJSONObject("health");
        if (h != null) {
            long at = h.optLong("at");
            boolean sameDay = day(at, zone).equals(day(now, zone));
            if (h.has("steps") && sameDay) {
                v.steps = String.format(Locale.US, "%,d", h.optLong("steps"));
                if (now - at > HOUR) v.stepsSub = "AT " + time(at, zone);
            }
            if (h.has("bpm") && now - h.optLong("bpmAt") < 24 * HOUR) {
                v.heart = h.optLong("bpm") + " BPM";
                v.heartSub = "AT " + time(h.optLong("bpmAt"), zone);
            }
            String note = h.optString("note", null);
            if (v.steps == null) v.stepsSub = note;
            if (v.heart == null) v.heartSub = note;
        }

        JSONObject n = s.optJSONObject("net");
        if (n != null) {
            v.netKind = n.optString("kind", null);
            v.netName = n.optString("name", null);
            JSONObject t = s.optJSONObject("speed");
            boolean same = t != null && t.optString("on").equals(n.optString("id"));
            if (s.optBoolean("testing") && v.busy) {
                v.speed = "TESTING";
            } else if (same && t.has("mbps") && now - t.optLong("at") < 12 * HOUR) {
                v.speed = mbps(t.optDouble("mbps"));
                v.speedSub = "TESTED " + time(t.optLong("at"), zone);
            } else if (same && !t.has("mbps") && now - t.optLong("at") < HOUR / 4) {
                v.speed = "NO RESULT";
                v.speedSub = "TAP TO RETRY";
            } else if (n.optDouble("linkMbps", 0) > 0) {
                v.speed = mbps(n.optDouble("linkMbps"));
                v.speedSub = "LINK / TAP TO TEST";
            } else {
                v.speed = "OFFLINE".equals(v.netKind) ? "--" : "TAP TO TEST";
            }
        }

        JSONObject b = s.optJSONObject("battery");
        if (b != null) {
            v.batteryPct = b.optInt("pct", -1);
            v.charging = b.optBoolean("charging");
            long left = b.optLong("leftMs", -1) - (now - b.optLong("at"));
            v.batterySub = v.batteryPct < 0 ? null : v.batteryPct + "%";
            v.battery = v.charging && v.batteryPct >= 100 ? "FULL" : b.optLong("leftMs", -1) > 0 && left > 0 ? hoursMinutes(left) : v.charging ? "CHARGING" : "LEARNING";
        }
        return v;
    }

    static String hoursMinutes(long ms) {
        long m = ms / 60000;
        return m / 60 + " H " + m % 60 + " M";
    }

    static String mbps(double v) {
        return (v < 10 ? String.format(Locale.US, "%.1f", v) : String.format(Locale.US, "%,d", Math.round(v))) + " MBPS";
    }

    static String degF(double c) {
        return Math.round(c * 1.8 + 32) + "\u00B0F";
    }

    static String time(long ms, ZoneId zone) {
        return HHMM.format(Instant.ofEpochMilli(ms).atZone(zone));
    }

    private static LocalDate day(long ms, ZoneId zone) {
        return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate();
    }

    /** The entry (in seconds) that falls on today, as ms. */
    private static long today(JSONArray list, long now, ZoneId zone) {
        for (int i = 0; list != null && i < list.length(); i++) {
            long ms = list.optLong(i) * 1000;
            if (day(ms, zone).equals(day(now, zone))) return ms;
        }
        return 0;
    }

    private static JSONObject fresh(JSONObject s, String key, long now, int hours) {
        JSONObject o = s.optJSONObject(key);
        return o != null && now - o.optLong("at") < hours * HOUR ? o : null;
    }
}
