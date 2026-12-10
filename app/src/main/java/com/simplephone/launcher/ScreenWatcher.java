package com.simplephone.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.Build;

/**
 * When the screen turns off (phone locked), put everything back to the start:
 * close pop-ups (for example USSD messages) and show the home screen.
 * Skipped during a call or a ringing alarm.
 */
final class ScreenWatcher {
    private static BroadcastReceiver receiver;

    private ScreenWatcher() {}

    static synchronized void start(Context context) {
        if (receiver != null) return;
        Context app = context.getApplicationContext();
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { reset(app); }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
        } else {
            app.registerReceiver(receiver, f);
        }
    }

    /** True while a call is ringing or going on, or an alarm is ringing. */
    static boolean busy(Context c) {
        if (CallManager.hasCalls() || AlarmActivity.ringing) return true;
        AudioManager am = c.getSystemService(AudioManager.class);
        if (am == null) return false;
        int mode = am.getMode();
        return mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
                || mode == AudioManager.MODE_RINGTONE;
    }

    static void reset(Context c) {
        if (busy(c)) return;
        PopupCloser closer = PopupCloser.instance;
        if (closer != null) {
            // Allowed by the accessibility helper: press Back to close pop-ups, then Home.
            closer.closeEverything();
        } else {
            // Without the helper we can only try to bring the home screen to the front.
            try {
                c.startActivity(new Intent(c, HomeActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            } catch (Exception ignored) {
            }
        }
    }
}
