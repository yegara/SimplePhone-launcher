package com.simplephone.launcher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.text.format.DateFormat;

import java.util.Calendar;

/** Schedules the app's own alarms with Android's AlarmManager. */
final class Alarms {
    static final int SNOOZE = 99;
    static final String EXTRA_INDEX = "alarmIndex";

    private Alarms() {}

    /** Next time alarm i should ring, or -1 if it is off. */
    static long nextTime(Context c, int i) {
        if (!Prefs.alarmOn(c, i)) return -1;
        int days = Prefs.alarmDays(c, i);
        Calendar now = Calendar.getInstance();
        for (int d = 0; d <= 7; d++) {
            Calendar t = Calendar.getInstance();
            t.add(Calendar.DAY_OF_YEAR, d);
            t.set(Calendar.HOUR_OF_DAY, Prefs.alarmHour(c, i));
            t.set(Calendar.MINUTE, Prefs.alarmMinute(c, i));
            t.set(Calendar.SECOND, 0);
            t.set(Calendar.MILLISECOND, 0);
            if (!t.after(now)) continue;
            int bit = 1 << (t.get(Calendar.DAY_OF_WEEK) - 1);
            if (days == 0 || (days & bit) != 0) return t.getTimeInMillis();
        }
        return -1;
    }

    private static PendingIntent intent(Context c, int index) {
        Intent i = new Intent(c, AlarmActivity.class)
                .putExtra(EXTRA_INDEX, index)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 1000 + index, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent showIntent(Context c) {
        return PendingIntent.getActivity(c, 2000, new Intent(c, HomeActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void set(Context c, long when, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, showIntent(c)), pi);
        } catch (SecurityException e) {
            // No exact-alarm permission (only possible on Android 12): ring within a few minutes instead.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    /** (Re)schedules every alarm. Call after any change, after boot and after an alarm rings. */
    static void scheduleAll(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        for (int i = 0; i < Prefs.ALARMS; i++) {
            PendingIntent pi = intent(c, i);
            long t = nextTime(c, i);
            if (t > 0) set(c, t, pi);
            else am.cancel(pi);
        }
    }

    static void snooze(Context c, int minutes) {
        set(c, System.currentTimeMillis() + minutes * 60_000L, intent(c, SNOOZE));
    }

    /** Called when alarm i rings: one-time alarms switch themselves off. */
    static void onRang(Context c, int index) {
        if (index >= 0 && index < Prefs.ALARMS && Prefs.alarmDays(c, index) == 0) {
            Prefs.setAlarmOn(c, index, false);
        }
        scheduleAll(c);
    }

    /** Text for the home screen, e.g. "Alarm 6:30 Wednesday", or "" if none. */
    static String nextText(Context c) {
        long best = -1;
        for (int i = 0; i < Prefs.ALARMS; i++) {
            long t = nextTime(c, i);
            if (t > 0 && (best < 0 || t < best)) best = t;
        }
        if (best < 0) return "";
        String time = DateFormat.format(Prefs.use24h(c) ? "HH:mm" : "h:mm", best).toString();
        Calendar when = Calendar.getInstance();
        when.setTimeInMillis(best);
        Calendar today = Calendar.getInstance();
        String day;
        if (when.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
                && when.get(Calendar.YEAR) == today.get(Calendar.YEAR)) {
            day = "today";
        } else {
            today.add(Calendar.DAY_OF_YEAR, 1);
            boolean tomorrow = when.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR);
            day = tomorrow ? "tomorrow" : DateFormat.format("EEEE", best).toString();
        }
        return "Alarm " + time + " " + day;
    }
}
