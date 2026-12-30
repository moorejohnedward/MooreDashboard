package com.moore.dashboard;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The public data feeds. Each parse method takes the reply text, so it can be tested without a phone. */
public final class Feeds {
    private Feeds() {}

    static final double KONA_LAT = 19.64, KONA_LON = -156.00;

    // ---- requests ----

    /** Current conditions, sunrise and sunset. Falls back to the Kona airport station near Hawaii Island. */
    static JSONObject weather(double lat, double lon, JSONObject old) throws Exception {
        try {
            return parseWeather(get("https://api.open-meteo.com/v1/forecast?latitude=" + d(lat, 2) + "&longitude=" + d(lon, 2)
                    + "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,wind_direction_10m,weather_code"
                    + "&daily=sunrise,sunset&forecast_days=3&timezone=auto&timeformat=unixtime", 12000));
        } catch (Exception e) {
            if (Math.abs(lat - KONA_LAT) > 1 || Math.abs(lon - KONA_LON) > 1.2) throw e;
            JSONObject w = parseStation(get("https://api.weather.gov/stations/PHKO/observations/latest", 12000));
            if (old != null) {
                w.put("rise", old.optJSONArray("rise"));
                w.put("set", old.optJSONArray("set"));
            }
            return w;
        }
    }

    static JSONObject alerts(double lat, double lon) throws Exception {
        return parseAlerts(get("https://api.weather.gov/alerts/active?point=" + d(lat, 4) + "," + d(lon, 4), 12000));
    }

    static JSONObject volcano() throws Exception {
        return parseVolcano(get("https://volcanoes.usgs.gov/hans-public/api/volcano/getElevatedVolcanoes", 12000));
    }

    static JSONObject sea(double lat, double lon) throws Exception {
        try {
            return parseSea(get(seaUrl(lat, lon), 12000));
        } catch (Exception e) {
            return parseSea(get(seaUrl(KONA_LAT, -156.05), 12000));
        }
    }

    private static String seaUrl(double lat, double lon) {
        return "https://marine-api.open-meteo.com/v1/marine?latitude=" + d(lat, 2) + "&longitude=" + d(lon, 2)
                + "&current=wave_height,wave_period,sea_surface_temperature&timeformat=unixtime";
    }

    /** Ground elevation in feet above sea level from the USGS survey. */
    static double groundFeet(double lat, double lon) throws Exception {
        return parseGround(get("https://epqs.nationalmap.gov/v1/json?x=" + d(lon, 5) + "&y=" + d(lat, 5) + "&units=Feet&wkid=4326&includeDate=False", 7000));
    }

    // ---- parsing ----

    static JSONObject parseWeather(String text) throws JSONException {
        JSONObject r = new JSONObject(text), c = r.getJSONObject("current"), day = r.getJSONObject("daily");
        JSONObject w = new JSONObject();
        w.put("tempC", c.getDouble("temperature_2m"));
        copy(c, "relative_humidity_2m", w, "humidity");
        copy(c, "wind_speed_10m", w, "windKmh");
        copy(c, "wind_direction_10m", w, "windDeg");
        w.put("sky", sky(c.optInt("weather_code", -1)));
        w.put("rise", day.getJSONArray("sunrise"));
        w.put("set", day.getJSONArray("sunset"));
        return w;
    }

    static JSONObject parseStation(String text) throws JSONException {
        JSONObject p = new JSONObject(text).getJSONObject("properties"), w = new JSONObject();
        w.put("tempC", p.getJSONObject("temperature").getDouble("value"));
        copy(p.optJSONObject("relativeHumidity"), "value", w, "humidity");
        copy(p.optJSONObject("windSpeed"), "value", w, "windKmh");
        copy(p.optJSONObject("windDirection"), "value", w, "windDeg");
        w.put("sky", p.optString("textDescription", ""));
        return w;
    }

    static JSONObject parseAlerts(String text) throws JSONException {
        JSONArray in = new JSONObject(text).getJSONArray("features"), out = new JSONArray();
        for (int i = 0; i < in.length(); i++) {
            JSONObject p = in.getJSONObject(i).getJSONObject("properties");
            if (!"Actual".equals(p.optString("status", "Actual"))) continue;
            String event = p.getString("event"), low = event.toLowerCase(Locale.US);
            JSONObject a = new JSONObject();
            a.put("event", event);
            a.put("level", low.contains("warning") || low.contains("emergency") ? 3 : low.contains("watch") ? 2 : 1);
            a.put("end", iso(p.isNull("ends") ? p.optString("expires") : p.optString("ends")));
            out.put(a);
        }
        return new JSONObject().put("list", out);
    }

    /** The highest alert among the volcanoes of Hawaii (their Smithsonian numbers start with 3320). */
    static JSONObject parseVolcano(String text) throws JSONException {
        JSONArray in = new JSONArray(text);
        String name = "Hawaii";
        int top = 0;
        for (int i = 0; i < in.length(); i++) {
            JSONObject o = in.getJSONObject(i);
            if (!o.optString("vnum").startsWith("3320")) continue;
            String a = o.optString("alert_level").toUpperCase(Locale.US);
            int l = a.equals("WARNING") ? 3 : a.equals("WATCH") ? 2 : a.equals("ADVISORY") ? 1 : 0;
            if (l > top) {
                top = l;
                name = o.optString("volcano_name", "Hawaii");
            }
        }
        return new JSONObject().put("name", name).put("level", top);
    }

    static JSONObject parseSea(String text) throws JSONException {
        JSONObject c = new JSONObject(text).getJSONObject("current"), s = new JSONObject();
        s.put("heightM", c.getDouble("wave_height"));
        s.put("period", c.getDouble("wave_period"));
        copy(c, "sea_surface_temperature", s, "tempC");
        return s;
    }

    static double parseGround(String text) throws JSONException {
        double ft = Double.parseDouble(new JSONObject(text).get("value").toString());
        if (ft < -500 || ft > 25000) throw new JSONException("no ground here");
        return ft;
    }

    static String sky(int c) {
        return c < 0 ? "" : c == 0 ? "Clear" : c == 1 ? "Mostly clear" : c == 2 ? "Partly cloudy" : c == 3 ? "Overcast" : c <= 48 ? "Fog"
                : c <= 57 ? "Drizzle" : c <= 67 ? "Rain" : c <= 77 ? "Snow" : c <= 82 ? "Showers" : c <= 86 ? "Snow showers" : "Thunderstorm";
    }

    static long iso(String s) {
        try {
            return java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli();
        } catch (Exception e) {
            return 0;
        }
    }

    private static void copy(JSONObject from, String a, JSONObject to, String b) throws JSONException {
        if (from != null && !from.isNull(a)) to.put(b, from.getDouble(a));
    }

    private static String d(double v, int places) {
        return String.format(Locale.US, "%." + places + "f", v);
    }

    // ---- network ----

    static String get(String url, int timeout) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout);
            c.setRequestProperty("User-Agent", "MooreDashboard/1.0 (personal Android app)");
            c.setRequestProperty("Accept", "application/geo+json, application/json");
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > 4000000) throw new IOException("reply too large");
            }
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    /** Download speed in Mbps: 3 streams for at most 6 seconds and 30 MB. The first 0.8 s, while the link warms up, is not counted. */
    static double speedTest() throws Exception {
        final AtomicLong bytes = new AtomicLong();
        final long start = System.nanoTime(), stop = start + 6000000000L;
        Thread[] threads = new Thread[3];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread() {
                @Override
                public void run() {
                    HttpURLConnection c = null;
                    try {
                        c = (HttpURLConnection) new URL("https://speed.cloudflare.com/__down?bytes=10000000").openConnection();
                        c.setConnectTimeout(5000);
                        c.setReadTimeout(5000);
                        c.setUseCaches(false);
                        InputStream in = c.getInputStream();
                        byte[] buf = new byte[32768];
                        for (int n; (n = in.read(buf)) > 0 && System.nanoTime() < stop; ) bytes.addAndGet(n);
                    } catch (IOException e) {
                        // the other streams still count
                    } finally {
                        if (c != null) c.disconnect();
                    }
                }
            };
            threads[i].start();
        }
        long warmBytes = 0, warmAt = 0;
        while (true) {
            boolean alive = false;
            for (Thread t : threads) alive |= t.isAlive();
            long now = System.nanoTime();
            if (warmAt == 0 && now - start > 800000000L) {
                warmAt = now;
                warmBytes = bytes.get();
            }
            if (!alive || now > stop + 500000000L) break;
            Thread.sleep(20);
        }
        long end = System.nanoTime(), total = bytes.get();
        if (total < 100000) throw new IOException("no result");
        boolean warm = warmAt != 0 && total - warmBytes > 500000 && end - warmAt > 300000000L;
        return (warm ? total - warmBytes : total) * 8e3 / (warm ? end - warmAt : end - start);
    }
}
