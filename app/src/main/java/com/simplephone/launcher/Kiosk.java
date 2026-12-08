package com.simplephone.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

/**
 * Optional "full lock". Only works after the one-time computer setup
 * (adb shell dpm set-device-owner ...). Then the phone can only show this app:
 * no notification shade, no settings, no other apps, and it stays the home screen.
 */
final class Kiosk {
    /** While the family screen opens Android settings, the lock is paused for a while. */
    static long pauseUntil = 0;

    private Kiosk() {}

    static boolean isOwner(Context c) {
        DevicePolicyManager dpm = c.getSystemService(DevicePolicyManager.class);
        return dpm != null && dpm.isDeviceOwnerApp(c.getPackageName());
    }

    private static ComponentName admin(Context c) {
        return new ComponentName(c, AdminReceiver.class);
    }

    static void apply(Activity a) {
        if (!isOwner(a)) return;
        DevicePolicyManager dpm = a.getSystemService(DevicePolicyManager.class);
        ActivityManager am = a.getSystemService(ActivityManager.class);
        boolean locked = am.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
        boolean want = Prefs.kiosk(a) && System.currentTimeMillis() > pauseUntil;
        try {
            ComponentName admin = admin(a);
            // As device owner we can grant our own permissions and pin ourselves as home screen.
            String[] perms = Build.VERSION.SDK_INT >= 33
                    ? new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS,
                    Manifest.permission.POST_NOTIFICATIONS}
                    : new String[]{Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS};
            for (String p : perms) {
                dpm.setPermissionGrantState(admin, a.getPackageName(), p,
                        DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
            }
            IntentFilter home = new IntentFilter(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.addCategory(Intent.CATEGORY_DEFAULT);
            dpm.addPersistentPreferredActivity(admin, home, new ComponentName(a, HomeActivity.class));

            if (want) {
                dpm.setLockTaskPackages(admin, new String[]{a.getPackageName()});
                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS
                        | DevicePolicyManager.LOCK_TASK_FEATURE_KEYGUARD);
                if (!locked) a.startLockTask();
            } else if (locked) {
                a.stopLockTask();
            }
        } catch (Exception ignored) {
        }
    }

    static void pause(Activity a, long millis) {
        pauseUntil = System.currentTimeMillis() + millis;
        try {
            a.stopLockTask();
        } catch (Exception ignored) {
        }
    }

    /** Removes the full lock for good (needed before uninstalling the app). */
    @SuppressWarnings("deprecation")
    static void removeOwner(Activity a) {
        DevicePolicyManager dpm = a.getSystemService(DevicePolicyManager.class);
        try {
            a.stopLockTask();
        } catch (Exception ignored) {
        }
        try {
            dpm.setLockTaskPackages(admin(a), new String[0]);
            dpm.clearPackagePersistentPreferredActivities(admin(a), a.getPackageName());
            dpm.clearDeviceOwnerApp(a.getPackageName());
        } catch (Exception ignored) {
        }
    }
}
