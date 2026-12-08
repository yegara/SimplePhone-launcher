package com.simplephone.launcher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The home screen: a huge high-contrast clock, the date, battery,
 * and big speed-dial buttons. Hold the clock for 3 seconds for the family settings.
 */
public class HomeActivity extends Activity implements CallManager.Listener {
    private TextClock clock, date;
    private TextView battery, alarmLine, callBanner, missedText;
    private LinearLayout missedRow, grid;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable askPinRunnable = this::askPin;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateBattery(i); }
    };

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int m = Ui.dp(this, 6);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(m, m, m, m);

        // --- Clock: fills its area, yellow on black ---
        clock = new TextClock(this);
        clock.setTextColor(Prefs.clockColor(this));
        clock.setGravity(Gravity.CENTER);
        clock.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        clock.setMaxLines(1);
        clock.setIncludeFontPadding(false);
        clock.setAutoSizeTextTypeUniformWithConfiguration(40, 400, 2, TypedValue.COMPLEX_UNIT_SP);
        root.addView(clock, Ui.weight(true, 3.2f, 0));

        date = smallClock(34, Ui.WHITE);
        date.setFormat12Hour("EEEE\nd MMMM yyyy");
        date.setFormat24Hour("EEEE\nd MMMM yyyy");
        root.addView(date, Ui.wrap());

        battery = new TextView(this);
        battery.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        battery.setGravity(Gravity.CENTER);
        battery.setTypeface(Typeface.DEFAULT_BOLD);
        battery.setPadding(m, m, m, m);
        root.addView(battery, Ui.wrap());

        alarmLine = new TextView(this);
        alarmLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        alarmLine.setTextColor(Ui.WHITE);
        alarmLine.setGravity(Gravity.CENTER);
        alarmLine.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(alarmLine, Ui.wrap());

        // Holding the clock or date for 3 seconds opens the PIN box (for family only).
        View.OnTouchListener hold = (v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) handler.postDelayed(askPinRunnable, 3000);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)
                handler.removeCallbacks(askPinRunnable);
            return true;
        };
        clock.setOnTouchListener(hold);
        date.setOnTouchListener(hold);

        // --- "You are on a call" banner ---
        callBanner = Ui.bigButton(this, "ON A CALL – TAP TO RETURN", Ui.GREEN, Ui.WHITE);
        Ui.onClick(callBanner, v -> startActivity(new Intent(this, InCallActivity.class)));
        LinearLayout.LayoutParams cbl = Ui.wrap();
        cbl.height = Ui.dp(this, 90);
        cbl.setMargins(m, m, m, m);
        root.addView(callBanner, cbl);

        // --- Missed call banner ---
        missedRow = new LinearLayout(this);
        missedRow.setOrientation(LinearLayout.HORIZONTAL);
        missedText = Ui.bigButton(this, "", Ui.ORANGE, Ui.BLACK);
        missedText.setMaxLines(3);
        Ui.onClick(missedText, v -> {
            String n = Prefs.missedNumber(this);
            if (CallHelper.call(this, n)) Prefs.clearMissed(this);
            refreshMissed();
        });
        TextView clear = Ui.bigButton(this, "✕", Ui.GREY, Ui.WHITE);
        Ui.onClick(clear, v -> {
            Prefs.clearMissed(this);
            refreshMissed();
        });
        missedRow.addView(missedText, Ui.weight(false, 4f, m));
        missedRow.addView(clear, Ui.weight(false, 1f, m));
        LinearLayout.LayoutParams mrl = Ui.wrap();
        mrl.height = Ui.dp(this, 120);
        root.addView(missedRow, mrl);

        // --- Speed dial ---
        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        root.addView(grid, Ui.weight(true, 4.5f, 0));

        setContentView(root);
        VolumeGuard.start(this);

        if (!Prefs.setupDone(this)) {
            startActivity(new Intent(this, AdminActivity.class));
        }
    }

    private TextClock smallClock(int sp, int color) {
        TextClock t = new TextClock(this);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyClockFormat();
        buildSpeedDial();
        Alarms.scheduleAll(this);
        String next = Alarms.nextText(this);
        alarmLine.setText(next);
        alarmLine.setVisibility(next.isEmpty() ? View.GONE : View.VISIBLE);
        refreshMissed();
        onCallStateChanged();
        CallManager.addListener(this);
        Intent sticky = registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) updateBattery(sticky);
        hideStatusBar();
        VolumeGuard.maxOut(this);
        Kiosk.apply(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(askPinRunnable);
        CallManager.removeListener(this);
        try {
            unregisterReceiver(batteryReceiver);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideStatusBar();
    }

    /** Back does nothing on the home screen. */
    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() { }

    @Override
    public void onCallStateChanged() {
        callBanner.setVisibility(CallManager.hasCalls() ? View.VISIBLE : View.GONE);
        refreshMissed();
    }

    private void applyClockFormat() {
        String fmt = Prefs.use24h(this) ? "HH:mm" : "h:mm";
        clock.setFormat12Hour(fmt);
        clock.setFormat24Hour(fmt);
        clock.setTextColor(Prefs.clockColor(this));
    }

    private void buildSpeedDial() {
        grid.removeAllViews();
        List<Integer> filled = new ArrayList<>();
        for (int i = 0; i < Prefs.SLOTS; i++) {
            if (!Prefs.name(this, i).isEmpty() && !Prefs.number(this, i).isEmpty()) filled.add(i);
        }
        int m = Ui.dp(this, 6);
        if (filled.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("No contacts yet.\nFamily: hold the clock for 3 seconds to set up.");
            t.setTextColor(Ui.WHITE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            t.setGravity(Gravity.CENTER);
            grid.addView(t, Ui.weight(true, 1f, m));
            return;
        }
        int n = filled.size();
        int cols = n <= 3 ? 1 : 2;
        int rows = (n + cols - 1) / cols;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < cols; c++) {
                int k = r * cols + c;
                if (k < n) {
                    final int slot = filled.get(k);
                    TextView b = Ui.bigButton(this, Prefs.name(this, slot),
                            Prefs.slotColor(this, slot), Ui.WHITE);
                    Ui.onClick(b, v -> CallHelper.call(this, Prefs.number(this, slot)));
                    row.addView(b, Ui.weight(false, 1f, m));
                } else {
                    row.addView(new View(this), Ui.weight(false, 1f, m));
                }
            }
            grid.addView(row, Ui.weight(true, 1f, 0));
        }
    }

    private void refreshMissed() {
        String number = Prefs.missedNumber(this);
        if (number.isEmpty()) {
            missedRow.setVisibility(View.GONE);
            return;
        }
        String who = Prefs.missedName(this);
        if (who.isEmpty()) who = number;
        String time = DateFormat.getTimeFormat(this).format(new java.util.Date(Prefs.missedTime(this)));
        missedText.setText("MISSED CALL: " + who + " (" + time + ")\nTAP TO CALL BACK");
        missedRow.setVisibility(View.VISIBLE);
    }

    private void updateBattery(Intent i) {
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (level < 0 || scale <= 0) return;
        int pct = Math.round(level * 100f / scale);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        if (!charging && pct <= 20) {
            battery.setText("LOW BATTERY " + pct + "% – PLEASE CHARGE");
            battery.setTextColor(Ui.WHITE);
            battery.setBackgroundColor(Ui.RED);
        } else {
            battery.setText("Battery " + pct + "%" + (charging ? " (charging)" : ""));
            battery.setTextColor(0xFFBDBDBD);
            battery.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    @SuppressWarnings("deprecation")
    private void hideStatusBar() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    private void askPin() {
        EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        in.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        in.setGravity(Gravity.CENTER);
        new AlertDialog.Builder(this)
                .setTitle("Family PIN")
                .setView(in)
                .setPositiveButton("OK", (d, w) -> {
                    if (Prefs.pin(this).equals(in.getText().toString())) {
                        startActivity(new Intent(this, AdminActivity.class));
                    } else {
                        Toast.makeText(this, "Wrong PIN", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
