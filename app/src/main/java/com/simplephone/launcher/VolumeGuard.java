package com.simplephone.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/**
 * Keeps the call (earpiece) volume and the ringer volume at maximum.
 * Whenever anything changes the volume, it is put straight back.
 */
final class VolumeGuard {
    private static ContentObserver observer;
    private static BroadcastReceiver receiver;

    private VolumeGuard() {}

    static void maxOut(Context c) {
        if (!Prefs.lockVolume(c)) return;
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am == null) return;
        setMax(am, AudioManager.STREAM_VOICE_CALL);
        setMax(am, AudioManager.STREAM_RING);
        try {
            if (am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
                am.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
            }
        } catch (SecurityException ignored) {
            // Do Not Disturb is on and we were not given access to change it.
        }
    }

    private static void setMax(AudioManager am, int stream) {
        try {
            int max = am.getStreamMaxVolume(stream);
            if (am.getStreamVolume(stream) != max) am.setStreamVolume(stream, max, 0);
        } catch (Exception ignored) {
        }
    }

    /** Start watching for volume changes. Safe to call many times. */
    static synchronized void start(Context context) {
        final Context app = context.getApplicationContext();
        maxOut(app);
        if (observer != null) return;

        Handler main = new Handler(Looper.getMainLooper());
        observer = new ContentObserver(main) {
            @Override public void onChange(boolean selfChange) { maxOut(app); }
        };
        app.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, observer);

        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { maxOut(app); }
        };
        IntentFilter f = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
        } else {
            app.registerReceiver(receiver, f);
        }
    }
}
