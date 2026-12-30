package com.moore.dashboard;

/** Everything the board shows, already worded. null means "not known". */
public class V {
    public String place = "KAILUA-KONA", updated, stale;
    public boolean busy;

    public String temp, sky, humidity, wind, windDir;
    public float windDeg = Float.NaN;

    /** Levels: -1 unknown, 0 normal, 1 statement/advisory, 2 watch, 3 warning. */
    public String warn;
    public int warnMore, warnLevel = -1;
    public String volcano, volcanoText;
    public int volcanoLevel = -1;

    public String waves, seaTemp, sunrise, sunset;
    /** 0 at sunrise, 1 at sunset, -1 at night or unknown. */
    public float sun = -1;

    public String elevation, elevationSub, steps, stepsSub, heart, heartSub;

    public String netKind, netName, speed, speedSub;
    public String battery, batterySub;
    public int batteryPct = -1;
    public boolean charging;
}
