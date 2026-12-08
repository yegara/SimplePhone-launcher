package com.simplephone.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.DisconnectCause;
import android.telecom.InCallService;

/**
 * Android hands every incoming and outgoing call to this service once
 * "Simple Phone" is chosen as the default phone app.
 */
public class CallService extends InCallService {
    private static final String CHANNEL = "calls";
    private static final int NOTIF_ID = 1;

    private final Call.Callback callback = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            if (state == Call.STATE_ACTIVE) {
                VolumeGuard.maxOut(CallService.this);
                if (Prefs.loudspeaker(CallService.this)) {
                    setAudioRoute(CallAudioState.ROUTE_SPEAKER);
                }
            }
            if (state == Call.STATE_DISCONNECTED) rememberIfMissed(call);
            updateNotification(false);
            CallManager.changed();
        }
    };

    @Override
    public void onCallAdded(Call call) {
        CallManager.service = this;
        VolumeGuard.start(this);
        call.registerCallback(callback);
        CallManager.add(call);
        updateNotification(true);
        openCallScreen();
    }

    @Override
    public void onCallRemoved(Call call) {
        call.unregisterCallback(callback);
        CallManager.remove(call);
        if (!CallManager.hasCalls()) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(NOTIF_ID);
        } else {
            updateNotification(false);
        }
    }

    @Override
    public void onCallAudioStateChanged(CallAudioState audioState) {
        CallManager.changed();
    }

    @Override
    public void onDestroy() {
        if (CallManager.service == this) CallManager.service = null;
        super.onDestroy();
    }

    private void rememberIfMissed(Call call) {
        DisconnectCause cause = call.getDetails().getDisconnectCause();
        if (cause != null && cause.getCode() == DisconnectCause.MISSED) {
            String number = CallManager.numberOf(call);
            String name = Names.lookup(this, number);
            Prefs.setMissed(this, name == null ? "" : name, number, System.currentTimeMillis());
        }
    }

    private Intent callScreenIntent() {
        return new Intent(this, InCallActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    private void openCallScreen() {
        try {
            startActivity(callScreenIntent());
        } catch (Exception ignored) {
            // The full-screen notification below will open it instead.
        }
    }

    /** Shows a notification; while ringing it also pops the call screen over the lock screen. */
    private void updateNotification(boolean allowFullScreen) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Calls", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(null, null); // Android plays the ringtone itself
            nm.createNotificationChannel(ch);
        }
        Call call = CallManager.current();
        if (call == null) return;
        boolean ringing = CallManager.state(call) == Call.STATE_RINGING;
        String number = CallManager.numberOf(call);
        String name = Names.lookup(this, number);

        PendingIntent pi = PendingIntent.getActivity(this, 0, callScreenIntent(),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle(ringing ? "Incoming call" : "On a call - tap to return")
                .setContentText(name != null ? name : (number.isEmpty() ? "Unknown caller" : number))
                .setCategory(Notification.CATEGORY_CALL)
                .setOngoing(true)
                .setContentIntent(pi);
        if (ringing && allowFullScreen) b.setFullScreenIntent(pi, true);
        try {
            nm.notify(NOTIF_ID, b.build());
        } catch (SecurityException ignored) {
        }
    }
}
