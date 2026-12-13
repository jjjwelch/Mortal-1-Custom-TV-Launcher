package dev.mortal1.launcher;

import android.accessibilityservice.AccessibilityService;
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
 *
 * It also opens Settings > IR remote: this Settings build can show an added (partner) entry but gives
 * it nothing to open, so OK or Right on the focused "IR remote" row starts IrRemoteActivity here,
 * and those two key presses (only those) are consumed.
 */
public class SettingsSounds extends AccessibilityService {
    static final String SETTINGS = "com.android.tv.settings";
    private static final String TAG = "M1Sounds";

    private Sfx sfx;

    @Override protected void onServiceConnected() {
        Log.i(TAG, "connected");
        if (sfx == null) sfx = new Sfx(this);
    }

    /** Whether Settings' focused row is the "IR remote" entry, from Settings' own focus events
     *  (the window-content cache read at key time can lag a row behind). */
    private volatile boolean irFocused;

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!SETTINGS.contentEquals(String.valueOf(e.getPackageName()))) return;
        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            android.view.accessibility.AccessibilityNodeInfo n = e.getSource();
            irFocused = hasTitle(n, 0);
        } else if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            irFocused = false;
        }
    }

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

    static final String IR_TITLE = "IR remote";
    private int consumeUp = -1;

    /** True if the row with focus in Settings is the added "IR remote" entry. */
    private boolean irRowFocused() {
        return irFocused && SETTINGS.contentEquals(String.valueOf(activePackage()));
    }

    private static boolean hasTitle(android.view.accessibility.AccessibilityNodeInfo n, int depth) {
        if (n == null || depth > 4) return false;
        if (IR_TITLE.contentEquals(String.valueOf(n.getText()))) return true;
        for (int i = 0; i < n.getChildCount(); i++) if (hasTitle(n.getChild(i), depth + 1)) return true;
        return false;
    }

    @Override protected boolean onKeyEvent(KeyEvent k) {
        int code = k.getKeyCode();
        if (k.getAction() == KeyEvent.ACTION_UP) {
            if (code == consumeUp) { consumeUp = -1; return true; }
            return false;
        }
        if (k.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (k.getRepeatCount() == 0 && (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_DPAD_RIGHT) && irRowFocused()) {
            consumeUp = code;
            play(Sfx.SELECT);
            try {
                startActivity(new android.content.Intent(this, IrRemoteActivity.class)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException ex) {
                Log.w(TAG, "couldn't open the IR remote screen", ex);
            }
            return true;
        }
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
        if (inSettings) play(sound);
        return false;                                     // Settings gets every other key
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
        sfx.play(which);
    }

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        if (sfx != null) sfx.release();
        super.onDestroy();
    }
}
