package com.moore.dashboard;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import javax.imageio.ImageIO;
import org.json.JSONArray;
import org.json.JSONObject;

/** Desktop check: runs the real parsing, wording and drawing code on made-up replies and saves pictures. */
public class Preview {
    static class AwtPen implements Pen {
        final Graphics2D g;
        final Font bold, regular;

        AwtPen(Graphics2D g) throws Exception {
            this.g = g;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            String dir = "/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF/";
            bold = Font.createFont(Font.TRUETYPE_FONT, new File(dir + "Roboto-Bold.ttf"));
            regular = Font.createFont(Font.TRUETYPE_FONT, new File(dir + "Roboto-Regular.ttf"));
        }

        Path2D path(float[] a, boolean close) {
            Path2D p = new Path2D.Float();
            for (int i = 0; i < a.length; i += 2) if (i == 0) p.moveTo(a[0], a[1]); else p.lineTo(a[i], a[i + 1]);
            if (close) p.closePath();
            return p;
        }

        public void fill(float[] xy, int c) { g.setColor(new Color(c, true)); g.fill(path(xy, true)); }
        public void stroke(float[] xy, boolean close, float w, int c) { g.setColor(new Color(c, true)); g.setStroke(new BasicStroke(w, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER)); g.draw(path(xy, close)); }
        public float measure(String s, float size, boolean b) { return (float) (b ? bold : regular).deriveFont(size).getStringBounds(s, g.getFontRenderContext()).getWidth(); }
        public void text(String s, float x, float y, float size, boolean b, int align, int c) {
            float w = measure(s, size, b);
            g.setFont((b ? bold : regular).deriveFont(size));
            g.setColor(new Color(c, true));
            g.drawString(s, align == LEFT ? x : align == RIGHT ? x - w : x - w / 2, y);
        }
    }

    static void save(V v, int w, int h, String name) throws Exception {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        Board.draw(new AwtPen(g), w, h, v, new String[] {"1305", "1205", "1105", "1005", "0905", "0805"});
        ImageIO.write(im, "png", new File(name));
    }

    static void is(Object got, Object want) {
        if (!String.valueOf(want).equals(String.valueOf(got))) throw new AssertionError("wanted " + want + ", got " + got);
    }

    public static void main(String[] a) throws Exception {
        String out = a[0] + "/";
        ZoneId z = ZoneId.of("Pacific/Honolulu");
        long now = ZonedDateTime.of(2026, 12, 30, 8, 5, 0, 0, z).toInstant().toEpochMilli(), r = ZonedDateTime.of(2026, 12, 30, 6, 54, 0, 0, z).toEpochSecond(), t = ZonedDateTime.of(2026, 12, 30, 17, 55, 0, 0, z).toEpochSecond();
        JSONObject s = new JSONObject();
        s.put("place", "Kailua-Kona").put("updatedAt", now);
        s.put("weather", Feeds.parseWeather("{\"current\":{\"temperature_2m\":25.6,\"relative_humidity_2m\":68,\"wind_speed_10m\":11.3,\"wind_direction_10m\":248,\"weather_code\":2},\"daily\":{\"sunrise\":[" + (r - 86400) + "," + r + "],\"sunset\":[" + (t - 86400) + "," + t + "]}}").put("at", now));
        s.put("alerts", Feeds.parseAlerts("{\"features\":[{\"properties\":{\"status\":\"Actual\",\"event\":\"High Surf Advisory\",\"ends\":\"2026-12-31T06:00:00-10:00\",\"expires\":\"2026-12-30T16:00:00-10:00\"}},{\"properties\":{\"status\":\"Actual\",\"event\":\"Wind Advisory\",\"ends\":null,\"expires\":\"2026-12-30T16:00:00-10:00\"}},{\"properties\":{\"status\":\"Actual\",\"event\":\"Flood Watch\",\"ends\":null,\"expires\":\"2026-12-30T06:00:00-10:00\"}},{\"properties\":{\"status\":\"Test\",\"event\":\"Tsunami Warning\",\"ends\":null,\"expires\":null}}]}").put("at", now));
        s.put("volcano", Feeds.parseVolcano("[{\"volcano_name\":\"Great Sitkin\",\"vnum\":\"311120\",\"alert_level\":\"WARNING\"},{\"volcano_name\":\"Kilauea\",\"vnum\":332010,\"alert_level\":\"WATCH\"}]").put("at", now));
        s.put("sea", Feeds.parseSea("{\"current\":{\"wave_height\":1.02,\"wave_period\":12.4,\"sea_surface_temperature\":25.8}}").put("at", now));
        is(Feeds.parseGround("{\"value\":\"1243.4\"}"), 1243.4);
        s.put("elevation", new JSONObject().put("feet", 1243.4).put("source", "USGS").put("at", now));
        s.put("health", new JSONObject().put("steps", 3482).put("bpm", 72).put("bpmAt", now - 300000).put("at", now));
        s.put("net", new JSONObject().put("kind", "WI-FI").put("name", "ShopNet-5G").put("id", "w").put("linkMbps", 866));
        s.put("speed", new JSONObject().put("on", "w").put("mbps", 118.4).put("at", now - 600000));
        s.put("battery", new JSONObject().put("pct", 78).put("leftMs", 14 * 3600000L + 32 * 60000).put("at", now));
        V v = Words.view(s, now, z);
        is(v.temp, "78\u00B0F"); is(v.wind, "7 MPH"); is(v.windDir, "WSW"); is(v.warn, "High Surf Advisory"); is(v.warnMore, 1); is(v.warnLevel, 1);
        is(v.volcano, "Kilauea"); is(v.volcanoLevel, 2); is(v.waves, "3.3 FT / 12 SEC"); is(v.sunrise, "0654"); is(v.sunset, "1755"); is(v.battery, "14 H 32 M"); is(v.speed, "118 MBPS");
        // On another network the old test result must not show.
        s.getJSONObject("net").put("id", "x");
        is(Words.view(s, now, z).speed, "866 MBPS");
        // Old alerts must read as unknown, never as "none".
        is(Words.view(s, now + 4 * 3600000L, z).warnLevel, -1);
        is(Words.view(s, now + 4 * 3600000L, z).stale, "WEATHER AS OF 0805");
        save(v, 1150, 1500, out + "usual.png");
        save(v, 1150, 1150, out + "square.png");
        V n = Words.view(new JSONObject(), now, z);
        save(n, 1150, 1500, out + "empty.png");
        V x = v;
        x.place = "Captain Cook, Hawaii County"; x.temp = "104\u00B0F"; x.sky = "Thunderstorm"; x.humidity = "100%"; x.wind = "118 MPH"; x.windDir = "WNW"; x.windDeg = 292; x.warn = "Hurricane Force Wind Warning"; x.warnLevel = 3; x.warnMore = 9;
        x.volcano = "Mauna Loa"; x.volcanoText = "Warning"; x.volcanoLevel = 3; x.waves = "28.5 FT / 18 SEC"; x.elevation = "13,796 FT"; x.elevationSub = "GPS \u00B1120 FT"; x.steps = "104,382"; x.stepsSub = "AT 2358"; x.heart = "188 BPM"; x.heartSub = "AT 2358";
        x.netName = "HawaiianTelcom-Guest-Upstairs-5G"; x.speed = "1,284 MBPS"; x.speedSub = "TESTED 2358"; x.battery = "38 H 59 M"; x.batterySub = "100%"; x.batteryPct = 12; x.stale = "WEATHER AS OF 2358"; x.sun = -1;
        save(x, 1150, 1500, out + "long.png");
        is(Release.newer("1.10", "1.9"), true); is(Release.newer("1.1", "1.1"), false); is(Release.newer("1.0", "1.1"), false); is(Release.newer("2", "1.9.9"), true);
        Release rel = Release.parse("{\"tag_name\":\"v1.2\",\"assets\":[{\"browser_download_url\":\"https://github.com/evil/x/releases/download/v1.2/x.apk\"},{\"browser_download_url\":\"https://github.com/moorejohnedward/MooreDashboard/releases/download/v1.2/MooreDashboard.apk\"}]}");
        is(rel.version, "1.2"); is(rel.url.contains("moorejohnedward"), true);
        System.out.println("all checks passed");
    }
}
