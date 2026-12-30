package com.moore.dashboard;

/** Draws the tactical board. Plain Java: no Android classes, so it can be previewed on a PC. */
public final class Board {
    private Board() {}

    // Row heights as shares of 100. res/layout/widget.xml uses the same numbers for clocks and tap areas.
    public static final float HEAD = 7, WEATHER = 22, CLOCK_LABEL = 5, CLOCK_TIME = 9, WARN = 11, HAZARD = 13, SUN = 9, BODY = 12, NET = 12;
    /** Side margin as a share of the width of 100. Also in widget.xml. */
    public static final float SIDE = 2;

    public static final String[] ZONE_LABELS = {"EASTERN", "CENTRAL", "MOUNTAIN", "PACIFIC", "ALASKA", "HAWAII"};
    public static final String[] ZONE_IDS = {"America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles", "America/Anchorage", "Pacific/Honolulu"};

    static final int GROUND = 0xFF05090F, PANEL = 0xFF0E1825, EDGE = 0xFF2C4A66, WHITE = 0xFFFFFFFF, SOFT = 0xFFB4C8DA;
    static final int CYAN = 0xFF27E8FF, LIME = 0xFF8CFF3F, AMBER = 0xFFFFC61A, ORANGE = 0xFFFF8A1F, RED = 0xFFFF4A4A, PINK = 0xFFFF6FB5, GRAY = 0xFF8499AD;

    /** Text size, in pixels, for the time in each clock cell. */
    public static float clockSize(float w, float h) {
        float cell = w * (100 - 2 * SIDE) / 100f / 6f;
        return Math.min(cell * 0.335f, h * CLOCK_TIME / 100f * 0.74f);
    }

    /** times: 6 clock texts to paint, or null when live clocks lie over the picture. */
    public static void draw(Pen p, float w, float h, V v, String[] times) {
        new Painter(p, w, h).all(v, times);
    }

    private static final class Painter {
        final Pen p;
        final float w, h, x0, inner, gap, line;

        Painter(Pen p, float w, float h) {
            this.p = p;
            this.w = w;
            this.h = h;
            x0 = w * SIDE / 100f;
            inner = w - 2 * x0;
            gap = Math.min(w, h) * 0.012f;
            line = Math.max(1.5f, Math.min(w, h) / 380f);
        }

        void all(V v, String[] times) {
            float cut = gap * 2.4f;
            p.fill(chamfer(0, 0, w, h, cut), GROUND);
            p.stroke(chamfer(line, line, w - 2 * line, h - 2 * line, cut), true, line * 1.4f, CYAN);
            float y = 0;
            head(v, y, hh(HEAD));
            y += hh(HEAD);
            weather(v, y, hh(WEATHER));
            y += hh(WEATHER);
            clocks(times, y, hh(CLOCK_LABEL), hh(CLOCK_TIME));
            y += hh(CLOCK_LABEL + CLOCK_TIME);
            warning(v, y, hh(WARN));
            y += hh(WARN);
            float half = inner / 2;
            int vc = level(v.volcanoLevel);
            cell(x0, y, half, hh(HAZARD), "VOLCANO" + (v.volcano == null ? "" : " / " + v.volcano.toUpperCase()), v.volcanoText == null ? "NO DATA" : v.volcanoText.toUpperCase(), null, vc, v.volcanoLevel > 0 ? vc : WHITE);
            cell(x0 + half, y, half, hh(HAZARD), "OCEAN" + (v.seaTemp == null ? "" : " / WATER " + v.seaTemp), or(v.waves), null, CYAN, WHITE);
            y += hh(HAZARD);
            sun(v, y, hh(SUN));
            y += hh(SUN);
            float third = inner / 3;
            cell(x0, y, third, hh(BODY), "ELEVATION", or(v.elevation), v.elevationSub, LIME, WHITE, true);
            cell(x0 + third, y, third, hh(BODY), "STEPS", or(v.steps), v.stepsSub, AMBER, WHITE, true);
            cell(x0 + 2 * third, y, third, hh(BODY), "HEART", or(v.heart), v.heartSub, PINK, WHITE, true);
            y += hh(BODY);
            float nh = h - y - gap * 0.9f;
            float net = inner * 0.58f;
            cell(x0, y, net, nh, (v.netKind == null ? "NETWORK" : v.netKind) + (v.netName == null ? "" : " / " + v.netName), or(v.speed), v.speedSub, CYAN, WHITE);
            int bc = v.charging ? LIME : v.batteryPct < 0 ? GRAY : v.batteryPct <= 15 ? RED : v.batteryPct <= 35 ? AMBER : LIME;
            cell(x0 + net, y, inner - net, nh, v.charging ? "CHARGE TIME" : "BATTERY LEFT", or(v.battery), v.batterySub, bc, WHITE);
            if (v.batteryPct >= 0) {
                float bx = x0 + net + gap * 1.6f, bw = inner - net - gap * 3.2f, by = y + nh - gap * 1.15f, bh = Math.max(2, gap * 0.45f);
                p.fill(box(bx, by, bw, bh), EDGE);
                p.fill(box(bx, by, bw * v.batteryPct / 100f, bh), bc);
            }
        }

        void head(V v, float y, float rh) {
            float size = rh * 0.5f, base = y + rh * 0.7f, left = x0 + gap * 1.8f, right = w - x0 - gap * 1.8f;
            String note = v.busy ? "UPDATING" : v.stale != null ? v.stale : v.updated == null ? "TAP TO UPDATE" : "UPDATED " + v.updated;
            float nw = p.measure(note, size * 0.86f, true);
            p.text(note, right, base, size * 0.86f, true, Pen.RIGHT, v.busy || v.stale != null ? AMBER : SOFT);
            float m = size * 0.62f, my = y + rh * 0.52f;
            p.fill(new float[] {left, my - m / 2, left + m, my, left, my + m / 2}, LIME);
            fit(v.place.toUpperCase(), left + m * 1.5f, base, size, true, Pen.LEFT, LIME, right - nw - gap * 2 - left - m * 1.5f);
        }

        void weather(V v, float y, float rh) {
            panel(x0, y, inner, rh, CYAN);
            float pad = gap * 2.2f, left = x0 + pad, dial = Math.min(rh * 0.76f, inner * 0.23f), dx = x0 + inner - pad - dial / 2, dy = y + rh / 2;
            float tempW = inner * 0.40f;
            fit(or(v.temp), left, y + rh * 0.60f, rh * 0.60f, true, Pen.LEFT, WHITE, tempW - pad - gap);
            fit(v.sky == null ? "NO WEATHER YET" : v.sky.toUpperCase(), left, y + rh * 0.86f, rh * 0.165f, true, Pen.LEFT, CYAN, tempW - pad - gap);
            float mx = x0 + tempW + gap, mw = dx - dial / 2 - gap * 2 - mx;
            p.stroke(new float[] {mx - gap, y + rh * 0.14f, mx - gap, y + rh * 0.86f}, false, line, EDGE);
            float lab = rh * 0.125f, val = rh * 0.225f;
            fit("HUMIDITY", mx, y + rh * 0.23f, lab, true, Pen.LEFT, SOFT, mw);
            fit(or(v.humidity), mx, y + rh * 0.45f, val, true, Pen.LEFT, WHITE, mw);
            fit("WIND" + (v.windDir == null ? "" : " FROM " + v.windDir), mx, y + rh * 0.65f, lab, true, Pen.LEFT, SOFT, mw);
            fit(or(v.wind), mx, y + rh * 0.87f, val, true, Pen.LEFT, WHITE, mw);
            dial(dx, dy, dial / 2, v.windDeg);
        }

        /** A bearing ring. The arrow flies with the wind: its tail is where the wind comes from. */
        void dial(float cx, float cy, float r, float deg) {
            for (int i = 0; i < 24; i++) {
                boolean major = i % 6 == 0;
                float[] a = at(cx, cy, r, i * 15), b = at(cx, cy, r * (major ? 0.80f : 0.90f), i * 15);
                if (i != 0) p.stroke(new float[] {a[0], a[1], b[0], b[1]}, false, line * (major ? 2f : 1.1f), major ? CYAN : EDGE);
            }
            float n = r * 0.30f;
            p.text("N", cx, cy - r + n * 0.75f, n, true, Pen.CENTER, WHITE);
            if (Float.isNaN(deg)) return;
            float to = deg + 180, a = r * 0.60f;
            float[] tip = at(cx, cy, a, to), l = at(cx, cy, a, to + 145), rr = at(cx, cy, a, to - 145), mid = at(cx, cy, a * 0.32f, to + 180);
            p.fill(new float[] {tip[0], tip[1], l[0], l[1], mid[0], mid[1], rr[0], rr[1]}, AMBER);
        }

        void clocks(String[] times, float y, float lh, float th) {
            float cw = inner / 6, size = clockSize(w, h);
            for (int i = 0; i < 6; i++) {
                float x = x0 + i * cw;
                boolean home = i == 5;
                panel(x, y, cw, lh + th, home ? LIME : AMBER);
                fit(ZONE_LABELS[i], x + cw / 2, y + lh * 0.86f, lh * 0.50f, true, Pen.CENTER, home ? LIME : AMBER, cw - gap * 2.4f);
                if (times != null) p.text(times[i], x + cw / 2, y + lh + th / 2 + size * 0.355f, size, true, Pen.CENTER, WHITE);
            }
        }

        void warning(V v, float y, float rh) {
            int c = level(v.warnLevel);
            boolean lit = v.warnLevel >= 1;
            float in = gap / 2, x = x0 + in, yy = y + in, ww = inner - 2 * in, hh = rh - 2 * in;
            if (lit) p.fill(chamfer(x, yy, ww, hh, gap * 1.6f), c);
            else panel(x0, y, inner, rh, c);
            int ink = lit ? GROUND : c;
            float s = hh * 0.52f, tx = x + gap * 1.8f, my = yy + hh / 2;
            p.fill(new float[] {tx, my + s / 2, tx + s * 0.55f, my - s / 2, tx + s * 1.1f, my + s / 2}, ink);
            int hole = lit ? c : PANEL;
            p.fill(box(tx + s * 0.50f, my - s * 0.14f, s * 0.10f, s * 0.34f), hole);
            p.fill(box(tx + s * 0.50f, my + s * 0.27f, s * 0.10f, s * 0.10f), hole);
            String text = v.warn == null ? "WARNINGS: NO DATA" : v.warnLevel == 0 ? "NO ACTIVE WARNINGS" : v.warn.toUpperCase();
            float left = tx + s * 1.1f + gap * 1.5f, right = x + ww - gap * 2, more = 0;
            if (v.warnMore > 0) {
                String m = "+" + v.warnMore;
                more = p.measure(m, hh * 0.44f, true) + gap * 1.5f;
                p.text(m, right, my + hh * 0.155f, hh * 0.44f, true, Pen.RIGHT, ink);
            }
            fit(text, left, my + hh * 0.155f, hh * 0.44f, true, Pen.LEFT, lit ? GROUND : c == GRAY ? SOFT : c, right - more - left);
        }

        void sun(V v, float y, float rh) {
            float size = rh * 0.42f, base = y + rh * 0.66f, lab = rh * 0.26f, left = x0 + gap * 1.8f, right = w - x0 - gap * 1.8f;
            float lw = Math.max(p.measure("SUNRISE", lab, true), p.measure("0000", size, true));
            p.text("SUNRISE", left, y + rh * 0.34f, lab, true, Pen.LEFT, SOFT);
            p.text(or(v.sunrise), left, y + rh * 0.80f, size, true, Pen.LEFT, AMBER);
            p.text("SUNSET", right, y + rh * 0.34f, lab, true, Pen.RIGHT, SOFT);
            p.text(or(v.sunset), right, y + rh * 0.80f, size, true, Pen.RIGHT, ORANGE);
            float a = left + lw + gap * 2, b = right - lw - gap * 2, my = y + rh * 0.55f;
            p.stroke(new float[] {a, my, b, my}, false, line * 1.4f, EDGE);
            for (int i = 0; i <= 12; i++) {
                float x = a + (b - a) * i / 12, t = rh * (i % 6 == 0 ? 0.20f : 0.11f);
                p.stroke(new float[] {x, my - t, x, my + t}, false, line * 1.2f, i % 6 == 0 ? SOFT : EDGE);
            }
            if (v.sun >= 0) {
                float x = a + (b - a) * Math.min(1, v.sun), d = rh * 0.24f;
                p.stroke(new float[] {a, my, x, my}, false, line * 2.6f, AMBER);
                p.fill(new float[] {x, my - d, x + d, my, x, my + d, x - d, my}, AMBER);
            }
        }

        void cell(float x, float y, float cw, float ch, String label, String value, String sub, int accent, int ink) {
            cell(x, y, cw, ch, label, value, sub, accent, ink, false);
        }

        /** top: the small note stands beside the label, so that the value has the whole width. */
        void cell(float x, float y, float cw, float ch, String label, String value, String sub, int accent, int ink, boolean top) {
            panel(x, y, cw, ch, accent);
            float left = x + gap * 1.7f, room = cw - gap * 3.4f;
            float lw = Math.min(room, p.measure(label, ch * 0.185f, true));
            fit(label, left, y + ch * 0.33f, ch * 0.185f, true, Pen.LEFT, accent, room);
            if (top) {
                if (sub != null) fit(sub, x + cw - gap * 1.7f, y + ch * 0.33f, ch * 0.165f, true, Pen.RIGHT, SOFT, room - lw - gap);
                fit(value, left, y + ch * 0.77f, ch * 0.40f, true, Pen.LEFT, ink, room);
                return;
            }
            float size = ch * 0.37f, base = y + ch * 0.75f;
            float sw = sub == null ? 0 : Math.min(room * 0.42f, p.measure(sub, ch * 0.18f, true));
            if (sub != null) fit(sub, x + cw - gap * 1.7f, base, ch * 0.18f, true, Pen.RIGHT, SOFT, room * 0.42f);
            fit(value, left, base, size, true, Pen.LEFT, ink, room - (sw > 0 ? sw + gap : 0));
        }

        void panel(float x, float y, float cw, float ch, int accent) {
            float in = gap / 2, c = gap * 1.6f;
            x += in;
            y += in;
            cw -= gap;
            ch -= gap;
            p.fill(chamfer(x, y, cw, ch, c), PANEL);
            p.stroke(chamfer(x, y, cw, ch, c), true, line, EDGE);
            float a = Math.min(ch * 0.30f, gap * 3f);
            p.stroke(new float[] {x, y + c + a, x, y + c, x + c, y, x + c + a, y}, false, line * 2.2f, accent);
            p.stroke(new float[] {x + cw, y + ch - c - a, x + cw, y + ch - c, x + cw - c, y + ch, x + cw - c - a, y + ch}, false, line * 2.2f, accent);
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

    static float[] at(float cx, float cy, float r, float deg) {
        double a = Math.toRadians(deg);
        return new float[] {cx + r * (float) Math.sin(a), cy - r * (float) Math.cos(a)};
    }

    static float[] box(float x, float y, float w, float h) {
        return new float[] {x, y, x + w, y, x + w, y + h, x, y + h};
    }

    static float[] chamfer(float x, float y, float w, float h, float c) {
        return new float[] {x + c, y, x + w, y, x + w, y + h - c, x + w - c, y + h, x, y + h, x, y + c};
    }
}
