package com.moore.dashboard;

/** Draws the tactical board. Plain Java: no Android classes, so it can be previewed on a PC. */
public final class Board {
    private Board() {}

    // Row heights as shares of 100. res/layout/widget.xml uses the same numbers for clocks and tap areas.
    public static final float HEAD = 8, WEATHER = 24, CLOCK_LABEL = 6, CLOCK_TIME = 11, WARN = 11, UPPER = 20, LOWER = 20;
    /** Where the network box starts and ends, as shares of the width between the margins. */
    public static final float NET_FROM = 0.44f, NET_TO = 0.74f;
    /** Side margin as a share of the width of 100. Also in widget.xml. */
    public static final float SIDE = 2;

    public static final String[] ZONE_LABELS = {"EAST", "CENTRAL", "MTN", "PACIFIC", "ALASKA", "HAWAII"};
    public static final String[] ZONE_IDS = {"America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles", "America/Anchorage", "Pacific/Honolulu"};

    static final int GROUND = 0xFF05090F, PANEL = 0xFF14212F, WHITE = 0xFFFFFFFF, SOFT = 0xFFC9D8E6;
    static final int CYAN = 0xFF27E8FF, LIME = 0xFF8CFF3F, AMBER = 0xFFFFC61A, ORANGE = 0xFFFF8A1F, RED = 0xFFFF4A4A, PINK = 0xFFFF6FB5, GRAY = 0xFF8499AD;

    /** Text size, in pixels, for the time in each clock cell. */
    public static float clockSize(float w, float h) {
        float cell = w * (100 - 2 * SIDE) / 100f / 6f;
        return Math.min(cell * 0.345f, h * CLOCK_TIME / 100f * 0.80f);
    }

    /** times: 6 clock texts to paint, or null when live clocks lie over the picture. */
    public static void draw(Pen p, float w, float h, V v, String[] times) {
        new Painter(p, w, h).all(v, times);
    }

    private static final class Painter {
        final Pen p;
        final float w, h, x0, inner, gap;

        Painter(Pen p, float w, float h) {
            this.p = p;
            this.w = w;
            this.h = h;
            x0 = w * SIDE / 100f;
            inner = w - 2 * x0;
            gap = Math.min(w, h) * 0.014f;
        }

        void all(V v, String[] times) {
            p.fill(chamfer(0, 0, w, h, gap * 2.4f), GROUND);
            float y = 0;
            head(v, y, hh(HEAD));
            y += hh(HEAD);
            weather(v, y, hh(WEATHER));
            y += hh(WEATHER);
            clocks(times, y, hh(CLOCK_LABEL), hh(CLOCK_TIME));
            y += hh(CLOCK_LABEL + CLOCK_TIME);
            warning(v, y, hh(WARN));
            y += hh(WARN);
            int vc = level(v.volcanoLevel);
            float q = inner / 4, uh = hh(UPPER);
            cell(x0, y, q, uh, v.volcano == null || v.volcanoLevel == 0 ? "VOLCANO" : v.volcano.toUpperCase(), v.volcanoText == null ? "NO DATA" : v.volcanoText.toUpperCase(), null, vc, v.volcanoLevel > 0 ? vc : WHITE);
            cell(x0 + q, y, q, uh, "WAVES", or(v.waves), v.wavePeriod, CYAN, WHITE);
            cell(x0 + 2 * q, y, q, uh, "OCEAN TEMP", or(v.seaTemp), null, CYAN, WHITE);
            cell(x0 + 3 * q, y, q, uh, "ELEV", or(v.elevation), v.elevationSub, LIME, WHITE);
            y += uh;
            float lh = h - y - gap, steps = inner * 0.21f, net = inner * NET_FROM, bat = inner * NET_TO;
            cell(x0, y, steps, lh, "STEPS", or(v.steps), v.stepsSub, AMBER, WHITE);
            cell(x0 + steps, y, net - steps, lh, "HEART", or(v.heart), v.heartSub, PINK, WHITE);
            cell(x0 + net, y, bat - net, lh, v.netName != null ? v.netName : v.netKind != null ? v.netKind : "NETWORK", or(v.speed), v.speedSub, CYAN, WHITE);
            int bc = v.batteryPct < 0 ? GRAY : v.charging ? LIME : v.batteryPct <= 15 ? RED : v.batteryPct <= 35 ? AMBER : LIME;
            cell(x0 + bat, y, inner - bat, lh, v.charging ? "FULL IN" : "BATTERY", or(v.battery), v.batterySub, bc, WHITE);
        }

        void head(V v, float y, float rh) {
            float size = rh * 0.56f, base = y + rh * 0.74f, left = x0 + gap * 1.5f, right = w - x0 - gap * 1.5f;
            String note = v.busy ? "UPDATING" : v.stale != null ? v.stale : v.updated == null ? "TAP TO UPDATE" : "UPDATED " + v.updated;
            float nw = p.measure(note, size * 0.86f, true);
            p.text(note, right, base, size * 0.86f, true, Pen.RIGHT, v.busy || v.stale != null ? AMBER : SOFT);
            fit(v.place.toUpperCase(), left, base, size, true, Pen.LEFT, LIME, right - nw - gap * 2 - left);
        }

        void weather(V v, float y, float rh) {
            panel(x0, y, inner, rh, PANEL);
            float left = x0 + gap * 2, tempW = inner * 0.42f;
            fit(or(v.temp), left, y + rh * 0.62f, rh * 0.62f, true, Pen.LEFT, WHITE, tempW - gap * 3);
            fit(v.sky == null ? "NO WEATHER YET" : v.sky.toUpperCase(), left, y + rh * 0.87f, rh * 0.18f, true, Pen.LEFT, CYAN, tempW - gap * 3);
            float a = x0 + tempW, aw = inner * 0.33f, b = a + aw, bw = inner - tempW - aw - gap * 2;
            pair("HUMIDITY", or(v.humidity), a, y, rh, aw - gap, true, WHITE);
            pair(v.windDir == null ? "WIND" : "WIND FROM " + v.windDir, or(v.wind), a, y, rh, aw - gap, false, WHITE);
            pair("SUNRISE", or(v.sunrise), b, y, rh, bw, true, AMBER);
            pair("SUNSET", or(v.sunset), b, y, rh, bw, false, ORANGE);
        }

        /** A label with its value under it, in the upper or lower half of the weather panel. */
        void pair(String label, String value, float x, float y, float rh, float room, boolean upper, int color) {
            float top = y + (upper ? 0 : rh * 0.44f);
            fit(label, x, top + rh * 0.21f, rh * 0.13f, true, Pen.LEFT, SOFT, room);
            fit(value, x, top + rh * 0.44f, rh * 0.245f, true, Pen.LEFT, color, room);
        }

        void clocks(String[] times, float y, float lh, float th) {
            float cw = inner / 6, size = clockSize(w, h);
            for (int i = 0; i < 6; i++) {
                float x = x0 + i * cw;
                boolean home = i == 5;
                panel(x, y, cw, lh + th, PANEL);
                fit(ZONE_LABELS[i], x + cw / 2, y + lh * 0.90f, lh * 0.56f, true, Pen.CENTER, home ? LIME : AMBER, cw - gap * 2);
                if (times != null) p.text(times[i], x + cw / 2, y + lh + th / 2 + size * 0.355f, size, true, Pen.CENTER, WHITE);
            }
        }

        /** A solid bar in the color of its level when something is in force, else a quiet one. */
        void warning(V v, float y, float rh) {
            boolean lit = v.warnLevel >= 1;
            int c = level(v.warnLevel), ink = lit ? GROUND : c == GRAY ? SOFT : c;
            panel(x0, y, inner, rh, lit ? c : PANEL);
            float size = rh * 0.44f, base = y + rh / 2 + size * 0.355f, left = x0 + gap * 2, right = x0 + inner - gap * 2, more = 0;
            if (v.warnMore > 0) {
                String m = "+" + v.warnMore;
                more = p.measure(m, size, true) + gap * 2;
                p.text(m, right, base, size, true, Pen.RIGHT, ink);
            }
            fit(v.warn == null ? "WARNINGS: NO DATA" : v.warnLevel == 0 ? "NO ACTIVE WARNINGS" : v.warn.toUpperCase(), left, base, size, true, Pen.LEFT, ink, right - more - left);
        }

        void cell(float x, float y, float cw, float ch, String label, String value, String sub, int accent, int ink) {
            if (value.equals("--") && sub != null) {   // no reading: say why, in full size
                value = sub;
                sub = null;
                ink = SOFT;
            }
            panel(x, y, cw, ch, PANEL);
            float left = x + gap * 1.8f, right = x + cw - gap * 1.8f, room = right - left, ls = ch * 0.20f, ss = ch * 0.175f, base = y + ch * 0.35f;
            float sw = sub == null ? 0 : Math.min(room * 0.52f, p.measure(sub, ss, true));
            if (sub != null) fit(sub, right, base, ss, true, Pen.RIGHT, SOFT, sw + 1);
            fit(label, left, base, ls, true, Pen.LEFT, accent, room - (sw > 0 ? sw + gap : 0));
            fit(value, left, y + ch * 0.81f, ch * 0.42f, true, Pen.LEFT, ink, room);
        }

        void panel(float x, float y, float cw, float ch, int color) {
            float in = gap / 2;
            p.fill(chamfer(x + in, y + in, cw - gap, ch - gap, gap * 1.6f), color);
        }

        void fit(String s, float x, float base, float size, boolean bold, int align, int color, float room) {
            float mw = p.measure(s, size, bold);
            if (mw > room && mw > 0) {
                float smaller = Math.max(size * 0.58f, size * 0.985f * room / mw);
                while (p.measure(s, smaller, bold) > room && s.length() > 2) s = s.substring(0, s.length() - 2).trim() + "\u2026";
                size = smaller;
            }
            p.text(s, x, base, size, bold, align, color);
        }

        float hh(float share) {
            return h * share / 100f;
        }
    }

    static String or(String s) {
        return s == null ? "--" : s;
    }

    static int level(int l) {
        return l < 0 ? GRAY : l == 0 ? LIME : l == 1 ? AMBER : l == 2 ? ORANGE : RED;
    }

    static float[] chamfer(float x, float y, float w, float h, float c) {
        return new float[] {x + c, y, x + w, y, x + w, y + h - c, x + w - c, y + h, x, y + h, x, y + c};
    }
}
