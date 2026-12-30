package com.moore.dashboard;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The newest version published on GitHub. */
final class Release {
    static final String REPO = "moorejohnedward/MooreDashboard";
    static final String LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";

    final String version, url;

    private Release(String version, String url) {
        this.version = version;
        this.url = url;
    }

    static Release parse(String text) throws JSONException {
        JSONObject r = new JSONObject(text);
        JSONArray files = r.getJSONArray("assets");
        for (int i = 0; i < files.length(); i++) {
            String url = files.getJSONObject(i).getString("browser_download_url");
            if (url.startsWith("https://github.com/" + REPO + "/") && url.endsWith(".apk")) return new Release(r.getString("tag_name").replaceFirst("^[vV]", ""), url);
        }
        throw new JSONException("no app file in this release");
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
