package com.simplephone.launcher;

import android.net.Uri;
import android.telecom.Call;
import android.telecom.InCallService;

import java.util.ArrayList;
import java.util.List;

/** Holds the calls that Android has handed to us, and tells the screens when they change. */
final class CallManager {
    interface Listener { void onCallStateChanged(); }

    static InCallService service;
    private static final List<Call> calls = new ArrayList<>();
    private static final List<Listener> listeners = new ArrayList<>();

    private CallManager() {}

    static void add(Call c) { calls.add(c); changed(); }
    static void remove(Call c) { calls.remove(c); changed(); }
    static boolean hasCalls() { return !calls.isEmpty(); }

    @SuppressWarnings("deprecation")
    static int state(Call c) { return c.getState(); }

    /** The call to show: a ringing one first, then a live one, then anything left. */
    static Call current() {
        for (Call c : calls) if (state(c) == Call.STATE_RINGING) return c;
        for (Call c : calls) {
            int s = state(c);
            if (s == Call.STATE_ACTIVE || s == Call.STATE_DIALING
                    || s == Call.STATE_CONNECTING || s == Call.STATE_SELECT_PHONE_ACCOUNT) return c;
        }
        return calls.isEmpty() ? null : calls.get(calls.size() - 1);
    }

    static String numberOf(Call c) {
        if (c == null || c.getDetails() == null) return "";
        Uri h = c.getDetails().getHandle();
        return h == null ? "" : h.getSchemeSpecificPart();
    }

    static void addListener(Listener l) { if (!listeners.contains(l)) listeners.add(l); }
    static void removeListener(Listener l) { listeners.remove(l); }

    static void changed() {
        for (Listener l : new ArrayList<>(listeners)) l.onCallStateChanged();
    }
}
