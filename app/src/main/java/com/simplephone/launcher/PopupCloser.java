package com.simplephone.launcher;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

/**
 * Optional accessibility helper (turned on once in Android's Accessibility settings).
 * Android does not let normal apps close another app's pop-up, such as a USSD message.
 * This helper can, by pressing Back and Home for us when the phone is locked.
 */
public class PopupCloser extends AccessibilityService {
    static volatile PopupCloser instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    /** The app whose window was last on top. */
    private volatile String topPackage = "";

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        ScreenWatcher.start(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && event.getPackageName() != null) {
            topPackage = event.getPackageName().toString();
        }
    }

    @Override
    public void onInterrupt() { }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    /** Close pop-ups and the notification panel, then go to the home screen. */
    void closeEverything() {
        if (Build.VERSION.SDK_INT >= 31) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);
        }
        if (!getPackageName().equals(topPackage)) {
            // Something else is on top (a USSD message, another app…): press Back twice.
            performGlobalAction(GLOBAL_ACTION_BACK);
            handler.postDelayed(() -> {
                if (!getPackageName().equals(topPackage) && !ScreenWatcher.busy(this)) {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                }
            }, 400);
        }
        handler.postDelayed(() -> {
            if (!ScreenWatcher.busy(this)) performGlobalAction(GLOBAL_ACTION_HOME);
        }, 900);
    }
}
