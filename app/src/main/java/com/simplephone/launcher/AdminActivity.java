package com.simplephone.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.SeekBar;
import java.util.Locale;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Family settings (behind the PIN): speed-dial contacts, options and one-time setup steps. */
public class AdminActivity extends Activity {
    private static final int REQ_ROLE = 50, REQ_PERMS = 60, REQ_PICK = 100;

    private final EditText[] names = new EditText[Prefs.SLOTS];
    private final EditText[] numbers = new EditText[Prefs.SLOTS];
    private CheckBox cb24, cbSpeaker, cbVolume, cbKiosk;
    private EditText pinField;
    private TextView statusText;
    private LinearLayout col;

    // colours
    private int clockColorSel;
    private final int[] slotColorSel = new int[Prefs.SLOTS];

    // volumes
    private SeekBar ringBar, alarmBar;

    // alarms
    private final CheckBox[] alarmOn = new CheckBox[Prefs.ALARMS];
    private final int[] alarmHour = new int[Prefs.ALARMS];
    private final int[] alarmMinute = new int[Prefs.ALARMS];
    private final Button[] alarmTime = new Button[Prefs.ALARMS];
    private final CheckBox[][] alarmDayBoxes = new CheckBox[Prefs.ALARMS][7];
    private final EditText[] alarmLabels = new EditText[Prefs.ALARMS];
    private static final String[] DAY_NAMES = {"Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // While family settings are open, the full lock is paused (so setup dialogs can open).
        // It comes back on SAVE & CLOSE, or by itself after 10 minutes.
        Kiosk.pause(this, 10 * 60 * 1000L);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF111111);
        sv.setFitsSystemWindows(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        col.setPadding(p, p, p, p * 3);
        sv.addView(col);

        heading("Family settings");
        statusText = label("", 18, Ui.YELLOW);

        heading("One-time setup");
        button("1. Make this the HOME screen", v ->
                startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)));
        button("2. Make this the PHONE app (big answer screen)", v -> requestDialerRole());
        button("3. Allow calls, contacts & notifications", v -> requestPerms());
        button("4. Allow volume control during Do Not Disturb", v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));
        button("5. Close pop-ups when locked: Accessibility > Simple Phone > On", v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        heading("Speed-dial buttons");
        label("Fill in up to 6 people. Empty ones are hidden.", 16, 0xFFBDBDBD);
        for (int i = 0; i < Prefs.SLOTS; i++) {
            final int slot = i;
            label("Button " + (i + 1), 20, Ui.WHITE).setTypeface(Typeface.DEFAULT_BOLD);
            names[i] = field("Name (e.g. Mary)", Prefs.name(this, i), InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            numbers[i] = field("Phone number", Prefs.number(this, i), InputType.TYPE_CLASS_PHONE);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Button pick = new Button(this);
            pick.setText("Pick from contacts");
            pick.setOnClickListener(v -> startActivityForResult(
                    new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI),
                    REQ_PICK + slot));
            Button clear = new Button(this);
            clear.setText("Clear");
            clear.setOnClickListener(v -> {
                names[slot].setText("");
                numbers[slot].setText("");
            });
            row.addView(pick, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f));
            row.addView(clear, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(row, Ui.wrap());
            label("Button colour", 16, 0xFFBDBDBD);
            slotColorSel[i] = Prefs.slotColor(this, i);
            swatches(Ui.BUTTON_CHOICES, slotColorSel[i], color -> slotColorSel[slot] = color);
        }

        heading("Clock colour");
        clockColorSel = Prefs.clockColor(this);
        swatches(Ui.CLOCK_CHOICES, clockColorSel, color -> clockColorSel = color);

        heading("Alarms");
        label("Tick an alarm to turn it on. No days ticked = rings once.", 16, 0xFFBDBDBD);
        for (int i = 0; i < Prefs.ALARMS; i++) addAlarmRow(i);

        heading("Volume");
        label("Phone calls (earpiece) always stay at maximum.", 16, 0xFFBDBDBD);
        ringBar = volumeBar("Ring volume", Prefs.ringVolume(this));
        button("Test ring volume (3 seconds)", v -> testSound(RingtoneManager.TYPE_RINGTONE,
                AudioManager.STREAM_RING, ringBar.getProgress()));
        alarmBar = volumeBar("Alarm volume", Prefs.alarmVolume(this));
        button("Test alarm volume (3 seconds)", v -> testSound(RingtoneManager.TYPE_ALARM,
                AudioManager.STREAM_ALARM, alarmBar.getProgress()));

        heading("Options");
        cb24 = check("24-hour clock", Prefs.use24h(this));
        cbSpeaker = check("Always use loudspeaker on calls", Prefs.loudspeaker(this));
        cbVolume = check("Lock the volumes (call at maximum, ring and alarm as set above)",
                Prefs.lockVolume(this));
        cbKiosk = check("Full lock: block notifications, settings and other apps "
                + "(needs the one-time computer setup, see README)", Prefs.kiosk(this));

        label("Family PIN (at least 4 digits)", 18, Ui.WHITE);
        pinField = field("PIN", Prefs.pin(this), InputType.TYPE_CLASS_NUMBER);

        heading("Other");
        button("Open Android settings (lock pauses 10 min)", v -> {
            save();
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        });
        if (Kiosk.isOwner(this)) {
            button("Remove full lock completely", v -> new AlertDialog.Builder(this)
                    .setTitle("Remove full lock?")
                    .setMessage("The phone will no longer be locked to this app. "
                            + "You need the computer setup again to turn it back on.")
                    .setPositiveButton("Remove", (d, w) -> {
                        Kiosk.removeOwner(this);
                        updateStatus();
                    })
                    .setNegativeButton("Cancel", null)
                    .show());
        }

        TextView done = Ui.bigButton(this, "SAVE & CLOSE", Ui.GREEN, Ui.WHITE);
        Ui.onClick(done, v -> {
            if (save()) {
                Kiosk.pauseUntil = 0;
                finish();
            }
        });
        LinearLayout.LayoutParams dl = Ui.wrap();
        dl.height = Ui.dp(this, 80);
        dl.topMargin = Ui.dp(this, 24);
        col.addView(done, dl);

        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (save()) {
            Kiosk.pauseUntil = 0;
            finish();
        }
    }

    private boolean save() {
        String pin = pinField.getText().toString().trim();
        if (pin.length() < 4) {
            Toast.makeText(this, "PIN must be at least 4 digits", Toast.LENGTH_LONG).show();
            return false;
        }
        for (int i = 0; i < Prefs.SLOTS; i++) {
            Prefs.setContact(this, i, names[i].getText().toString(), numbers[i].getText().toString());
        }
        Prefs.setPin(this, pin);
        Prefs.setOptions(this, cb24.isChecked(), cbSpeaker.isChecked(), cbVolume.isChecked(), cbKiosk.isChecked());
        Prefs.setClockColor(this, clockColorSel);
        for (int i = 0; i < Prefs.SLOTS; i++) Prefs.setSlotColor(this, i, slotColorSel[i]);
        Prefs.setVolumes(this, ringBar.getProgress(), alarmBar.getProgress());
        for (int i = 0; i < Prefs.ALARMS; i++) {
            int days = 0;
            for (int d = 0; d < 7; d++) if (alarmDayBoxes[i][d].isChecked()) days |= 1 << d;
            Prefs.setAlarm(this, i, alarmOn[i].isChecked(), alarmHour[i], alarmMinute[i], days,
                    alarmLabels[i].getText().toString());
        }
        Alarms.scheduleAll(this);
        VolumeGuard.maxOut(this);
        return true;
    }

    // ---------- colours ----------

    private interface ColorPicked { void picked(int color); }

    /** A row of colour squares; the chosen one gets a thick white frame. */
    private void swatches(int[] colors, int selected, ColorPicked onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.addView(row);
        int size = Ui.dp(this, 44), m = Ui.dp(this, 4);
        List<View> views = new ArrayList<>();
        for (int color : colors) {
            View v = new View(this);
            v.setBackground(swatchShape(color, color == selected));
            v.setOnClickListener(x -> {
                for (int k = 0; k < views.size(); k++) {
                    views.get(k).setBackground(swatchShape(colors[k], views.get(k) == x));
                }
                onPick.picked(color);
            });
            views.add(v);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(m, m, m, m);
            row.addView(v, lp);
        }
        col.addView(hs, Ui.wrap());
    }

    private GradientDrawable swatchShape(int color, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(Ui.dp(this, 8));
        d.setStroke(Ui.dp(this, selected ? 5 : 1), selected ? Ui.WHITE : 0xFF666666);
        return d;
    }

    // ---------- volume ----------

    private SeekBar volumeBar(String title, int value) {
        TextView t = label(title + ": " + value + "%", 18, Ui.WHITE);
        SeekBar bar = new SeekBar(this);
        bar.setMax(100);
        bar.setProgress(value);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                t.setText(title + ": " + p + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        LinearLayout.LayoutParams lp = Ui.wrap();
        lp.height = Ui.dp(this, 48);
        col.addView(bar, lp);
        return bar;
    }

    private Ringtone testing;

    private void testSound(int type, int stream, int percent) {
        if (testing != null) testing.stop();
        AudioManager am = getSystemService(AudioManager.class);
        try {
            am.setStreamVolume(stream, VolumeGuard.levelFor(am, stream, percent), 0);
        } catch (Exception ignored) {
        }
        testing = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(type));
        if (testing == null) return;
        testing.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(stream == AudioManager.STREAM_ALARM
                        ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .build());
        testing.play();
        final Ringtone r = testing;
        col.postDelayed(r::stop, 3000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (testing != null) testing.stop();
    }

    // ---------- alarms ----------

    private void addAlarmRow(int i) {
        alarmHour[i] = Prefs.alarmHour(this, i);
        alarmMinute[i] = Prefs.alarmMinute(this, i);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        alarmOn[i] = new CheckBox(this);
        alarmOn[i].setText("Alarm " + (i + 1));
        alarmOn[i].setTextColor(Ui.WHITE);
        alarmOn[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        alarmOn[i].setChecked(Prefs.alarmOn(this, i));
        alarmTime[i] = new Button(this);
        alarmTime[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        alarmTime[i].setText(timeText(alarmHour[i], alarmMinute[i]));
        alarmTime[i].setOnClickListener(v -> new TimePickerDialog(this, (tp, h, m) -> {
            alarmHour[i] = h;
            alarmMinute[i] = m;
            alarmTime[i].setText(timeText(h, m));
            alarmOn[i].setChecked(true);
        }, alarmHour[i], alarmMinute[i], cb24 != null ? cb24.isChecked() : Prefs.use24h(this)).show());
        top.addView(alarmOn[i], new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(alarmTime[i], new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tl = Ui.wrap();
        tl.topMargin = Ui.dp(this, 12);
        col.addView(top, tl);

        LinearLayout days = new LinearLayout(this);
        days.setOrientation(LinearLayout.HORIZONTAL);
        int mask = Prefs.alarmDays(this, i);
        // Show Monday first: Mo Tu We Th Fr Sa Su
        int[] order = {1, 2, 3, 4, 5, 6, 0};
        for (int d : order) {
            CheckBox cb = new CheckBox(this);
            cb.setText(DAY_NAMES[d]);
            cb.setTextColor(Ui.WHITE);
            cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            cb.setChecked((mask & (1 << d)) != 0);
            alarmDayBoxes[i][d] = cb;
            days.addView(cb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        col.addView(days, Ui.wrap());
        alarmLabels[i] = field("Label (e.g. Take medicine)", Prefs.alarmLabel(this, i),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    }

    private String timeText(int h, int m) {
        boolean h24 = cb24 != null ? cb24.isChecked() : Prefs.use24h(this);
        if (h24) return String.format(Locale.US, "%02d:%02d", h, m);
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return String.format(Locale.US, "%d:%02d %s", h12, m, h < 12 ? "AM" : "PM");
    }

    private void updateStatus() {
        RoleManager rm = getSystemService(RoleManager.class);
        boolean dialer = rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER);
        ResolveInfo ri = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
        boolean home = ri != null && getPackageName().equals(ri.activityInfo.packageName);
        boolean perms = missingPerms().isEmpty();
        statusText.setText(
                "Home screen: " + (home ? "YES ✔" : "NO – do step 1") + "\n"
                        + "Phone app: " + (dialer ? "YES ✔" : "NO – do step 2") + "\n"
                        + "Permissions: " + (perms ? "YES ✔" : "NO – do step 3") + "\n"
                        + "Close pop-ups: " + (PopupCloser.instance != null ? "YES ✔" : "NO – do step 5") + "\n"
                        + "Full lock: " + (Kiosk.isOwner(this) ? "set up ✔" : "not set up (optional)"));
    }

    private List<String> missingPerms() {
        List<String> want = new ArrayList<>();
        want.add(Manifest.permission.CALL_PHONE);
        want.add(Manifest.permission.READ_CONTACTS);
        if (Build.VERSION.SDK_INT >= 33) want.add(Manifest.permission.POST_NOTIFICATIONS);
        List<String> missing = new ArrayList<>();
        for (String p : want) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) missing.add(p);
        }
        return missing;
    }

    private void requestPerms() {
        List<String> missing = missingPerms();
        if (missing.isEmpty()) {
            Toast.makeText(this, "Already allowed ✔", Toast.LENGTH_SHORT).show();
        } else {
            requestPermissions(missing.toArray(new String[0]), REQ_PERMS);
        }
    }

    @SuppressWarnings("deprecation")
    private void requestDialerRole() {
        RoleManager rm = getSystemService(RoleManager.class);
        if (rm == null || !rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
            Toast.makeText(this, "This phone does not allow changing the phone app", Toast.LENGTH_LONG).show();
        } else if (rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
            Toast.makeText(this, "Already the phone app ✔", Toast.LENGTH_SHORT).show();
        } else {
            startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), REQ_ROLE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        updateStatus();
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        int slot = requestCode - REQ_PICK;
        if (slot >= 0 && slot < Prefs.SLOTS && resultCode == RESULT_OK && data != null && data.getData() != null) {
            String[] proj = {ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER};
            try (Cursor c = getContentResolver().query(data.getData(), proj, null, null, null)) {
                if (c != null && c.moveToFirst()) {
                    names[slot].setText(c.getString(0));
                    numbers[slot].setText(c.getString(1));
                }
            } catch (Exception e) {
                Toast.makeText(this, "Could not read that contact", Toast.LENGTH_SHORT).show();
            }
        }
        updateStatus();
    }

    // ---------- small builders ----------

    private void heading(String text) {
        TextView t = label(text, 26, Ui.YELLOW);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 6));
    }

    private TextView label(String text, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        col.addView(t, Ui.wrap());
        return t;
    }

    private EditText field(String hint, String value, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(inputType);
        e.setTextColor(Ui.WHITE);
        e.setHintTextColor(0xFF888888);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        col.addView(e, Ui.wrap());
        return e;
    }

    private CheckBox check(String text, boolean value) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setChecked(value);
        cb.setTextColor(Ui.WHITE);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        cb.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        col.addView(cb, Ui.wrap());
        return cb;
    }

    private void button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setOnClickListener(l);
        col.addView(b, Ui.wrap());
    }
}
