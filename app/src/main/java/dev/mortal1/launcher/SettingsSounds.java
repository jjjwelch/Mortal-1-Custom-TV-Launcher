package dev.mortal1.launcher;

import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Plays the launcher's interface sounds in Android TV Settings, at the launcher's sound level
 * (the speaker button under the gear: 1-3 or off).
 *
 * Settings is a separate app, and Android's own "system sounds" have one fixed volume set at boot,
 * so they can't follow the launcher's level. An accessibility service is the standard way for an
 * app to hear key presses and focus changes in other apps: it only listens (never consumes a key)
 * and only plays sounds while Settings is the app on screen.
 *   - cursor: an arrow press
 *   - select: OK / Enter
 *   - back:   Back
 * Shown as Settings > Accessibility > Solaros menu sounds. The launcher turns it on whenever the
 * home screen shows and whenever the setting is cleared (ensureEnabled, watched by LauncherActivity),
 * using WRITE_SECURE_SETTINGS granted by tv_launcher_install.bat. The box's Settings app clears
 * Android's accessibility service list every time it opens (seen with tv_a11y_watch.bat), and
 * Android also drops it when the launcher is stopped.
 */
public class SettingsSounds extends AccessibilityService {
    static final String SETTINGS = "com.android.tv.settings";
    private static final String TAG = "M1Sounds";

    private Sfx sfx;

    @Override protected void onServiceConnected() {
        Log.i(TAG, "connected");
        if (sfx == null) sfx = new Sfx(this);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }

    /** The app whose window has input focus, asked from Android at the moment of the key press. */
    private CharSequence activePackage() {
        try {
            android.view.accessibility.AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return null;
            CharSequence p = root.getPackageName();
            root.recycle();
            return p;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    @Override protected boolean onKeyEvent(KeyEvent k) {
        if (k.getAction() != KeyEvent.ACTION_DOWN) return false;
        int code = k.getKeyCode();
        int sound;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                sound = Sfx.CURSOR; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (k.getRepeatCount() > 0) return false;
                sound = Sfx.SELECT; break;
            case KeyEvent.KEYCODE_BACK:
                if (k.getRepeatCount() > 0) return false;
                sound = Sfx.BACK; break;
            default:
                return false;
        }
        CharSequence pkg = activePackage();
        boolean inSettings = pkg != null && SETTINGS.contentEquals(pkg);
        Log.d(TAG, KeyEvent.keyCodeToString(code) + " in " + pkg + (inSettings ? " -> sound" : ""));
        if (inSettings) play(sound);
        return false;                                     // never consume: Settings gets every key
    }

    static final String COMPONENT = "dev.mortal1.launcher/dev.mortal1.launcher.SettingsSounds";

    /** Adds this service to Android's enabled accessibility services if it's missing. */
    static void ensureEnabled(android.content.Context c) {
        if (c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        try {
            android.content.ContentResolver r = c.getContentResolver();
            String on = android.provider.Settings.Secure.getString(r,
                    android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            boolean listed = on != null && (on.contains(COMPONENT) || on.contains("dev.mortal1.launcher/.SettingsSounds"));
            if (!listed) {
                String v = (on == null || on.isEmpty() || "null".equals(on)) ? COMPONENT : on + ":" + COMPONENT;
                android.provider.Settings.Secure.putString(r,
                        android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, v);
                Log.i(TAG, "enabled the Settings sounds service");
            }
            if (android.provider.Settings.Secure.getInt(r, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1)
                android.provider.Settings.Secure.putInt(r, android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 1);
        } catch (RuntimeException e) {
            Log.w(TAG, "couldn't enable the Settings sounds service", e);
        }
    }

    private void play(int which) {
        if (sfx == null) sfx = new Sfx(this);
        Log.d(TAG, "play " + which + " at level " + sfx.level());
        sfx.play(which);
    }

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        if (sfx != null) sfx.release();
        super.onDestroy();
    }
}
