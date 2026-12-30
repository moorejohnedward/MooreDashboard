package com.moore.dashboard;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;

/** Live mode: updates when the screen comes on and each minute while it stays on. Sleeps with the screen off. */
public class LiveService extends Service {
    private HandlerThread thread;
    private Handler handler;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(tick);
            Updater.run(LiveService.this, false);
            if (((PowerManager) getSystemService(POWER_SERVICE)).isInteractive()) handler.postDelayed(tick, 60000);
        }
    };
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            handler.removeCallbacks(tick);
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) handler.post(tick);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        thread = new HandlerThread("live");
        thread.start();
        handler = new Handler(thread.getLooper());
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screen, f);
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        try {
            startForeground(1, note());
            handler.removeCallbacks(tick);
            handler.post(tick);
        } catch (RuntimeException e) {   // Android refuses this without location access
            Store.setLive(this, false);
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private Notification note() {
        Notification.Builder b = new Notification.Builder(this);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Class<?> k = Class.forName("android.app.NotificationChannel");
                Object channel = k.getConstructor(String.class, CharSequence.class, int.class).newInstance("live", "Live mode", 2);
                NotificationManager.class.getMethod("createNotificationChannel", k).invoke(getSystemService(NOTIFICATION_SERVICE), channel);
                b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(this, "live");
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
        return b.setSmallIcon(R.drawable.ic_note).setContentTitle("Moore Dashboard is live").setContentText("Updating while the screen is on").setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build();
    }

    @Override
    public void onDestroy() {
        unregisterReceiver(screen);
        handler.removeCallbacksAndMessages(null);
        thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
