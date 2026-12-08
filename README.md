# Simple Phone – a big-clock launcher for Dad

What Dad sees:
- **A huge yellow-on-black clock** with AM/PM, the day and date underneath, and the battery level (it turns into a red "PLEASE CHARGE" bar below 20%).
- **Up to 6 big coloured speed-dial buttons.** One tap calls that person.
- **Incoming calls:** a full-screen page with the caller's name, a giant green **ANSWER** button and a red **DECLINE** button.
- **During a call:** giant **END CALL** and **LOUDSPEAKER** buttons. The volume buttons do nothing on this screen.
- **Missed calls:** a big orange "MISSED CALL: Mary – TAP TO CALL BACK" bar on the home screen.

What is locked:
- **Call and ring volume stay at maximum.** If anything changes them, they go straight back. If the phone is set to silent or vibrate, it goes back to ringing.
- Back does nothing. There's no app drawer. The status bar is hidden.
- Settings are behind a **family PIN**: hold the clock for 3 seconds. The default PIN is **1234**, so change it.
- With the optional **full lock** (below), Dad can't pull down notifications, open settings or open other apps at all.

Needs Android 10 or newer.

---

## 1. Get the APK (the install file)

### Option A: GitHub, no software to install
1. Create a free account at github.com and make a **new repository** (private is fine).
2. Choose **"uploading an existing file"** and drag in **everything in this folder**, including the hidden `.github` folder. If your computer hides it, use GitHub Desktop or `git push`.
3. Open the **Actions** tab. The "Build APK" run starts by itself and takes about 3–5 minutes.
4. When it shows a green tick, open the run and download **SimplePhone-apk** under *Artifacts*. Unzip it to get `app-debug.apk`.

### Option B: Android Studio
Open this folder in Android Studio, wait for it to sync, then choose **Build → Build APK(s)**.

## 2. Install it on Dad's phone
Copy `app-debug.apk` to the phone, for example over WhatsApp, email or USB, then tap it. Allow "Install unknown apps" when Android asks.

## 3. One-time setup on the phone
Open **Simple Phone**. The family settings page opens by itself the first time. Then:
1. **Make this the HOME screen**: pick *Simple Phone* and choose *Always*.
2. **Make this the PHONE app**: choose *Simple Phone*. This is what gives Dad the big answer screen and the locked volume during calls.
3. **Allow calls, contacts & notifications.**
4. Optional: **Allow volume control during Do Not Disturb.**
5. Fill in the speed-dial names and numbers, or use *Pick from contacts*.
6. Change the PIN, then tap **SAVE & CLOSE**.

## 4. Optional: full lock (stronger, needs a computer once)
Without this step, Dad can still swipe down from the top of the screen to reach Android's quick settings. The full lock blocks that completely.

1. On Dad's phone, temporarily **remove all accounts** (Settings → Accounts, including Google). Android refuses this step while any account exists. You can add them back afterwards.
2. Turn on *Developer options → USB debugging* and connect the phone to a computer that has `adb` (Android platform-tools).
3. Run:
   ```
   adb shell dpm set-device-owner com.simplephone.launcher/.AdminReceiver
   ```
4. Unplug the phone, add the accounts back, and open Simple Phone. It now locks itself in. Make sure the full-lock option is ticked in the family settings.

While the family settings are open, the lock pauses. It comes back when you tap SAVE & CLOSE, or by itself after 10 minutes.
To undo the full lock (needed before you can uninstall the app), go to Family settings → **Remove full lock completely**.

## Notes
- Phones from different makers behave a little differently. Some brands (Xiaomi, Huawei, Oppo) may also need "Autostart" or "No battery restrictions" turned on for Simple Phone.
- Emergency calls still work: Android always allows them.
- If you ever need the old phone app back, go to Android Settings → Apps → Default apps.
