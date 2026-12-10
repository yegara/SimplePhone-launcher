package com.simplephone.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

/** Full-screen ringing alarm with a giant STOP button and a SNOOZE button. */
public class AlarmActivity extends Activity implements CallManager.Listener {
    private static final int SNOOZE_MINUTES = 10;
    private static final long AUTO_STOP_MS = 10 * 60 * 1000L;

    /** True while an alarm is on screen (the phone is not reset when locked). */
    static volatile boolean ringing;

    private MediaPlayer player;
    private Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ringing = true;
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        int index = getIntent().getIntExtra(Alarms.EXTRA_INDEX, -1);
        Alarms.onRang(this, index);
        VolumeGuard.start(this);

        int m = Ui.dp(this, 10);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(m, m * 3, m, m);
        root.setFitsSystemWindows(true);

        TextView title = text("ALARM", 40, Ui.YELLOW);
        root.addView(title, Ui.wrap());

        TextClock now = new TextClock(this);
        String fmt = Prefs.use24h(this) ? "HH:mm" : "h:mm";
        now.setFormat12Hour(fmt);
        now.setFormat24Hour(fmt);
        now.setTextColor(Prefs.clockColor(this));
        now.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        now.setGravity(Gravity.CENTER);
        now.setMaxLines(1);
        now.setAutoSizeTextTypeUniformWithConfiguration(40, 300, 2, TypedValue.COMPLEX_UNIT_SP);
        root.addView(now, Ui.weight(true, 1.4f, 0));

        String label = (index >= 0 && index < Prefs.ALARMS) ? Prefs.alarmLabel(this, index) : "";
        if (index == Alarms.SNOOZE) label = "Snoozed alarm";
        if (!label.isEmpty()) root.addView(text(label, 34, Ui.WHITE), Ui.wrap());

        TextView stop = Ui.bigButton(this, "STOP", Ui.RED, Ui.WHITE);
        Ui.onClick(stop, v -> finish());
        TextView snooze = Ui.bigButton(this, "SNOOZE " + SNOOZE_MINUTES + " MIN", Ui.BLUE, Ui.WHITE);
        Ui.onClick(snooze, v -> {
            Alarms.snooze(this, SNOOZE_MINUTES);
            finish();
        });
        root.addView(stop, Ui.weight(true, 1.6f, m));
        root.addView(snooze, Ui.weight(true, 1f, m));
        setContentView(root);

        startSound();
        handler.postDelayed(() -> finish(), AUTO_STOP_MS);
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void startSound() {
        Uri uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception e) {
            player = null;
        }
        vibrator = getSystemService(Vibrator.class);
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 800, 600}, 0));
        }
    }

    private void stopSound() {
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            player.release();
            player = null;
        }
        if (vibrator != null) vibrator.cancel();
    }

    @Override
    protected void onResume() {
        super.onResume();
        CallManager.addListener(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        CallManager.removeListener(this);
    }

    /** A phone call coming in silences the alarm and snoozes it. */
    @Override
    public void onCallStateChanged() {
        if (CallManager.hasCalls()) {
            Alarms.snooze(this, SNOOZE_MINUTES);
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        stopSound();
        ringing = false;
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() { }
}
