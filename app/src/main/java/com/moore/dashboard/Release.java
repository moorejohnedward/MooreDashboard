package com.moore.dashboard;

import org.json.JSONException;
import org.json.JSONObject;

/** The newest version published in the project's download folder on GitHub. */
final class Release {
    static final String LATEST = "https://raw.githubusercontent.com/moorejohnedward/MooreDashboard/main/download/latest.json";
    static final String APK = "https://raw.githubusercontent.com/moorejohnedward/MooreDashboard/main/download/MooreDashboard.apk";

    final String version, url = APK;

    private Release(String version) {
        this.version = version;
    }

    static Release parse(String text) throws JSONException {
        return new Release(new JSONObject(text).getString("version"));
    }

    /** 1.10 is newer than 1.9. */
    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = part(x, i) - part(y, i);
            if (d != 0) return d > 0;
        }
        return false;
    }

    private static int part(String[] p, int i) {
        try {
            return i < p.length ? Integer.parseInt(p[i].replaceAll("\\D.*", "")) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
