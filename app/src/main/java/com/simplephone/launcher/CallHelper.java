package com.simplephone.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.telecom.TelecomManager;
import android.widget.Toast;

/** Places an outgoing call. */
final class CallHelper {
    static final int REQ_CALL_PERMISSION = 77;

    private CallHelper() {}

    /** @return true if the call was started. */
    static boolean call(Activity a, String number) {
        if (number == null || number.trim().isEmpty()) return false;
        if (a.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, REQ_CALL_PERMISSION);
            Toast.makeText(a, "Please press ALLOW, then try again", Toast.LENGTH_LONG).show();
            return false;
        }
        VolumeGuard.maxOut(a);
        Uri uri = Uri.fromParts("tel", number.trim(), null);
        Bundle extras = new Bundle();
        if (Prefs.loudspeaker(a)) {
            extras.putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true);
        }
        try {
            TelecomManager tm = a.getSystemService(TelecomManager.class);
            tm.placeCall(uri, extras);
        } catch (Exception e) {
            a.startActivity(new Intent(Intent.ACTION_CALL, uri));
        }
        return true;
    }
}
