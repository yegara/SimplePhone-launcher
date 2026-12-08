package com.simplephone.launcher;

import android.content.Context;
import android.content.SharedPreferences;

/** All saved settings. Only changeable from the PIN-protected family screen. */
final class Prefs {
    static final int SLOTS = 6;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("simplephone", Context.MODE_PRIVATE);
    }

    static String name(Context c, int i) { return sp(c).getString("name" + i, ""); }
    static String number(Context c, int i) { return sp(c).getString("number" + i, ""); }

    static void setContact(Context c, int i, String name, String number) {
        sp(c).edit().putString("name" + i, name.trim()).putString("number" + i, number.trim()).apply();
    }

    static String pin(Context c) { return sp(c).getString("pin", "1234"); }
    static void setPin(Context c, String pin) { sp(c).edit().putString("pin", pin).apply(); }

    static boolean use24h(Context c) { return sp(c).getBoolean("use24h", false); }
    static boolean loudspeaker(Context c) { return sp(c).getBoolean("loudspeaker", false); }
    static boolean lockVolume(Context c) { return sp(c).getBoolean("lockVolume", true); }
    static boolean kiosk(Context c) { return sp(c).getBoolean("kiosk", true); }
    static boolean setupDone(Context c) { return sp(c).getBoolean("setupDone", false); }

    static void setOptions(Context c, boolean use24h, boolean loudspeaker, boolean lockVolume, boolean kiosk) {
        sp(c).edit()
                .putBoolean("use24h", use24h)
                .putBoolean("loudspeaker", loudspeaker)
                .putBoolean("lockVolume", lockVolume)
                .putBoolean("kiosk", kiosk)
                .putBoolean("setupDone", true)
                .apply();
    }

    // ---- last missed call, shown as a big banner on the home screen ----
    static String missedName(Context c) { return sp(c).getString("missedName", ""); }
    static String missedNumber(Context c) { return sp(c).getString("missedNumber", ""); }
    static long missedTime(Context c) { return sp(c).getLong("missedTime", 0); }

    static void setMissed(Context c, String name, String number, long time) {
        sp(c).edit().putString("missedName", name).putString("missedNumber", number)
                .putLong("missedTime", time).apply();
    }

    static void clearMissed(Context c) {
        sp(c).edit().remove("missedName").remove("missedNumber").remove("missedTime").apply();
    }
}
