package com.moore.dashboard;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Hands a downloaded update to Android, which asks before it installs and refuses any file not signed with this app's own key. */
public class Installer extends BroadcastReceiver {
    static void install(Context c, String url) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        int id = pi.createSession(p);
        PackageInstaller.Session s = pi.openSession(id);
        boolean ok = false;
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(30000);
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            InputStream in = h.getInputStream();
            OutputStream out = s.openWrite("app", 0, -1);
            byte[] buf = new byte[32768];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            s.fsync(out);
            out.close();
            h.disconnect();
            // Android adds the result to this intent, so it has to stay changeable. It names this class, so nobody else gets it.
            int mutable = Build.VERSION.SDK_INT >= 31 ? 0x02000000 : 0;
            s.commit(PendingIntent.getBroadcast(c, 9, new Intent(c, Installer.class), PendingIntent.FLAG_UPDATE_CURRENT | mutable).getIntentSender());
            ok = true;
        } finally {
            if (!ok) s.abandon();
            s.close();
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
            Toast.makeText(c, "Android did not install the update. If Auto Blocker is on, turn it off and try again.", Toast.LENGTH_LONG).show();
        }
    }
}
