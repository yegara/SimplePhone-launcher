package com.simplephone.launcher;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract;

/** Turns a phone number into a name (speed-dial list first, then the phone's contacts). */
final class Names {
    private Names() {}

    static String digits(String s) {
        return s == null ? "" : s.replaceAll("[^0-9]", "");
    }

    /** Compares the last 9 digits, so "+254 712 345678" matches "0712345678". */
    static boolean sameNumber(String a, String b) {
        String x = digits(a), y = digits(b);
        if (x.isEmpty() || y.isEmpty()) return false;
        int n = Math.min(9, Math.min(x.length(), y.length()));
        if (n < 6 && x.length() != y.length()) return false;
        return x.substring(x.length() - n).equals(y.substring(y.length() - n));
    }

    /** Returns a name, or null if the number is not known. */
    static String lookup(Context c, String number) {
        if (number == null || number.isEmpty()) return null;
        for (int i = 0; i < Prefs.SLOTS; i++) {
            if (!Prefs.name(c, i).isEmpty() && sameNumber(number, Prefs.number(c, i))) {
                return Prefs.name(c, i);
            }
        }
        if (c.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor cur = c.getContentResolver().query(uri,
                new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception ignored) {
        }
        return null;
    }
}
