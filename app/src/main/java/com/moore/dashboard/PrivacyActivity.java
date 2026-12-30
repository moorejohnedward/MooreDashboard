package com.moore.dashboard;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** What Health Connect shows when someone asks how this app uses health data. */
public class PrivacyActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        t.setPadding(pad, pad * 2, pad, pad);
        t.setTextSize(17);
        t.setTextColor(Board.WHITE);
        t.setBackgroundColor(Board.GROUND);
        t.setText("Moore Dashboard reads your steps and heart rate only to show them on your dashboard. They stay on this phone. They are not sent, sold or shared.");
        setContentView(t);
    }
}
