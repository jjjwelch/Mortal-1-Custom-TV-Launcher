package dev.mortal1.launcher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

/** HOME screen: orbit menu of sectors; OK opens the sector's app grid; BACK returns to the orbit. */
public final class LauncherActivity extends Activity {
    private OrbitMenuView map;
    private LinearLayout panel;
    private TextView panelTitle;
    private RecyclerView grid;
    private TextView hint;
    private AppCardAdapter cards;
    private int movingIndex = -1;                          // card being repositioned in the open grid, or -1
    private static final String HINT_ALL = "HOLD OK/ENTER TO ADD APP TO VIDEO OR MUSIC";
    private static final String HINT_MOVE = "\u25C0 \u25B2 \u25BC \u25B6  MOVE APP      OK / BACK  DONE";
    private static final int COLUMNS = 4;
    private final IconPack pack = new IconPack();
    private GroupOverrides overrides;
    private Map<String, List<AppEntry>> sectors = Collections.emptyMap();
    private final Handler main = new Handler(Looper.getMainLooper());
    private float dp;
    private Sfx sfx;

    // Sleep: the firmware's sleep service switches HDMI off after an idle hour (or on Power) and
    // tells us, so the animation stops while the TV is dark and the key that wakes the box doesn't
    // also act here (pressing OK to wake shouldn't launch an app).
    static final String ACTION_SLEEP = "dev.mortal1.launcher.SLEEP";
    static final String ACTION_WAKE = "dev.mortal1.launcher.WAKE";
    private boolean asleep, started, swallowWakeKey;
    private int swallowingCode = -1;
    private final BroadcastReceiver sleepWake = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (ACTION_SLEEP.equals(i.getAction())) {
                asleep = true;
                swallowWakeKey = true;
                map.setRunning(false);
            } else if (ACTION_WAKE.equals(i.getAction())) {
                asleep = false;
                swallowWakeKey = false;              // the waking key has been seen (or went to another app)
                if (started) map.setRunning(true);
                map.poke();
            }
        }
    };

    private final BroadcastReceiver packagesChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reload(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        overrides = new GroupOverrides(this);
        FrameLayout root = new FrameLayout(this);

        sfx = new Sfx(this);
        map = new OrbitMenuView(this);
        map.setSfx(sfx);
        map.setListener(this::openSector);
        map.setOnScreensaver(this::closeSector);         // never leave a static app grid up during the screensaver
        map.setSettingsAction(() -> {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException ex) {
                Toast.makeText(this, "Settings app not found", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(map, new FrameLayout.LayoutParams(-1, -1));

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xA6020810);          // see-through: the sky keeps moving behind the apps
        int pad = (int) (36 * dp);
        panel.setPadding(pad, (int) (28 * dp), pad, (int) (16 * dp));
        panel.setVisibility(View.GONE);
        panel.setClipChildren(false);

        panelTitle = new TextView(this);
        panelTitle.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        panelTitle.setTextColor(OrbitMenuView.CYAN);
        panelTitle.setTextSize(16);
        panelTitle.setLetterSpacing(0.15f);
        panelTitle.setVisibility(View.GONE);            // no header; only used to remember the open group
        panel.addView(panelTitle);

        grid = new RecyclerView(this);
        grid.setLayoutManager(new GridLayoutManager(this, COLUMNS));
        grid.setClipToPadding(false);
        grid.setClipChildren(false);          // let the enlarged focused card spill over its neighbours
        grid.setPadding(0, (int) (16 * dp), 0, (int) (24 * dp));
        grid.setItemAnimator(null);
        panel.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1f));

        hint = new TextView(this);
        hint.setTypeface(Typeface.MONOSPACE);
        hint.setTextColor(OrbitMenuView.DIM);
        hint.setTextSize(10);
        hint.setGravity(Gravity.CENTER);
        hint.setText(HINT_ALL);
        panel.addView(hint);

        root.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(packagesChanged, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(packagesChanged, f);
        IntentFilter sw = new IntentFilter(ACTION_SLEEP);
        sw.addAction(ACTION_WAKE);
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(sleepWake, sw, Context.RECEIVER_EXPORTED);
        else registerReceiver(sleepWake, sw);

        reload();
        askBluetoothOnce();
        SettingsSounds.ensureEnabled(this);
        IrRemoteSlices.grant(this);
        // The box's Settings app clears Android's list of accessibility services each time it opens,
        // which switched the Settings sounds service off just as it was needed. Watch the setting and
        // put the service straight back (the launcher keeps running while Settings is open).
        a11yWatch = new android.database.ContentObserver(new android.os.Handler(android.os.Looper.getMainLooper())) {
            @Override public void onChange(boolean selfChange) {
                map.removeCallbacks(reEnableSounds);
                map.postDelayed(reEnableSounds, 150);
            }
        };
        getContentResolver().registerContentObserver(
                android.provider.Settings.Secure.getUriFor(android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, a11yWatch);
        getContentResolver().registerContentObserver(
                android.provider.Settings.Secure.getUriFor(android.provider.Settings.Secure.ACCESSIBILITY_ENABLED), false, a11yWatch);
    }

    private android.database.ContentObserver a11yWatch;
    private final Runnable reEnableSounds = () -> SettingsSounds.ensureEnabled(this);

    /** Android 12+: the Bluetooth symbol needs BLUETOOTH_CONNECT. Ask once; the installer grants it on the box. */
    private void askBluetoothOnce() {
        if (android.os.Build.VERSION.SDK_INT < 31) return;
        if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        android.content.SharedPreferences sp = getSharedPreferences("sfx", MODE_PRIVATE);
        if (sp.getBoolean("askedBt", false)) return;
        sp.edit().putBoolean("askedBt", true).apply();
        requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, 1);
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packagesChanged);
        unregisterReceiver(sleepWake);
        if (a11yWatch != null) getContentResolver().unregisterContentObserver(a11yWatch);
        sfx.release();
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        // Android drops an app's accessibility service when the app is stopped (updates, restarts,
        // home-role changes), so switch the Settings sounds service back on whenever home shows.
        SettingsSounds.ensureEnabled(this);
        map.setBackgrounded(false);
        map.setRunning(!asleep);
        map.setMenuHidden(panel.getVisibility() == View.VISIBLE);
        if (panel.getVisibility() != View.VISIBLE) map.requestFocus();
    }

    // Paused = something see-through (the Settings theme) is on top: keep the sky moving, slowly.
    // Stopped = fully covered: stop drawing.
    @Override protected void onPause() {
        map.setBackgrounded(true);
        super.onPause();
    }
    @Override protected void onStart() {
        super.onStart();
        started = true;
    }
    @Override protected void onStop() {
        started = false;
        map.setRunning(false);
        super.onStop();
    }

    /** HOME pressed while we're already on top: go back to the chart. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        closeSector();
    }

    private void reload() {
        Executors.newSingleThreadExecutor().execute(() -> {
            if (!pack.isLoaded()) pack.load(this);
            List<AppEntry> apps = new AppRepository(this).load();
            Map<String, List<AppEntry>> grouped = Sectors.group(apps, pack, overrides);
            for (Map.Entry<String, List<AppEntry>> e : grouped.entrySet()) overrides.applyOrder(e.getKey(), e.getValue());
            main.post(() -> {
                sectors = grouped;
                // the selector only offers the three groups; the category sectors still drive the automatic picks
                List<String> names = new ArrayList<>();
                for (String n : new String[]{Sectors.VIDEO, Sectors.MUSIC, Sectors.ALL})
                    if (grouped.containsKey(n)) names.add(n);
                List<Integer> counts = new ArrayList<>();
                for (String n : names) counts.add(grouped.get(n).size());
                map.setSectors(names, counts);
                if (panel.getVisibility() == View.VISIBLE) {
                    String open = String.valueOf(panelTitle.getTag());
                    if (grouped.containsKey(open)) openSector(open); else closeSector();
                }
            });
        });
    }

    private void openSector(String sector) {
        List<AppEntry> apps = sectors.get(sector);
        if (apps == null) return;
        panelTitle.setTag(sector);
        panelTitle.setText("SECTOR  //  " + sector.toUpperCase(Locale.US) + "   [" + apps.size() + "]");
        int usable = getResources().getDisplayMetrics().widthPixels - (int) (72 * dp);
        int cardW = usable / 4 - (int) (16 * dp);
        int cardH = cardW * 9 / 16;
        movingIndex = -1;
        cards = new AppCardAdapter(apps, pack, cardW, cardH, this::launch, this::showOptions);
        grid.setAdapter(cards);
        showHint(sector);
        panel.setVisibility(View.VISIBLE);
        map.setMenuHidden(true);                        // selector, reticle and readout fade; the sky keeps playing
        grid.post(() -> {
            RecyclerView.ViewHolder first = grid.findViewHolderForAdapterPosition(0);
            if (first != null) first.itemView.requestFocus(); else grid.requestFocus();
        });
    }

    private void closeSector() {
        if (panel.getVisibility() != View.VISIBLE) return;
        panel.setVisibility(View.GONE);
        endMove();
        grid.setAdapter(null);       // releases decoded banners
        cards = null;
        map.setMenuHidden(false);
        map.setRunning(!asleep);
        map.requestFocus();
    }

    /** Tick which quick-access groups this app belongs in. */
    private void showOptions(AppEntry app) {
        String[] groups = GroupOverrides.GROUPS;
        boolean[] auto = new boolean[groups.length], checked = new boolean[groups.length];
        for (int i = 0; i < groups.length; i++) {
            auto[i] = Sectors.autoIn(groups[i], app);
            checked[i] = overrides.contains(groups[i], app, auto[i]);
        }
        android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.label.toUpperCase(Locale.US) + "  //  GROUPS")
                .setMultiChoiceItems(groups, checked, (d, i, on) -> checked[i] = on)
                .setPositiveButton("SAVE", (d, w) -> {
                    for (int i = 0; i < groups.length; i++) overrides.set(groups[i], app, checked[i], auto[i]);
                    reload();
                })
                .setNeutralButton("MOVE", (d, w) -> startMove(app))
                .setNegativeButton("CANCEL", null)
                .create();
        // the dialog is its own window, so it gets its own key hook for the sounds
        dlg.setOnKeyListener((d, code, ev) -> {
            if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (isArrow(code)) return moveFocus(dlg.getCurrentFocus(), code);
            if (ev.getRepeatCount() == 0) {
                if (isOk(code)) sfx.play(Sfx.SELECT);
                else if (code == KeyEvent.KEYCODE_BACK) sfx.play(Sfx.BACK);
            }
            return false;
        });
        dlg.show();
    }

    /** The add-to-group hint belongs to All Apps only; while moving, the move controls show instead. */
    private void showHint(String sector) {
        if (movingIndex >= 0) { hint.setText(HINT_MOVE); hint.setVisibility(View.VISIBLE); return; }
        hint.setText(HINT_ALL);
        hint.setVisibility(Sectors.ALL.equals(sector) ? View.VISIBLE : View.INVISIBLE);
    }

    private String openGroup() { return String.valueOf(panelTitle.getTag()); }

    /** Pick the card up: the D-pad slides it through the grid, OK or BACK puts it down and saves the order. */
    private void startMove(AppEntry app) {
        if (cards == null) return;
        int i = cards.indexOf(app);
        if (i < 0) return;
        movingIndex = i;
        cards.setMoving(app);
        showHint(openGroup());
    }

    private void endMove() {
        if (movingIndex < 0) return;
        movingIndex = -1;
        cards.setMoving(null);
        overrides.saveOrder(openGroup(), cards.apps());
        showHint(openGroup());
    }

    /** While moving a card, the D-pad moves it (one step sideways, one row up/down). */
    private boolean handleMoveKey(KeyEvent e) {
        int code = e.getKeyCode();
        boolean done = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_BUTTON_A;
        int d = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1
                : code == KeyEvent.KEYCODE_DPAD_UP ? -COLUMNS : code == KeyEvent.KEYCODE_DPAD_DOWN ? COLUMNS : 0;
        if (!done && d == 0) return false;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;     // swallow the matching key-up
        if (done) { endMove(); return true; }
        int to = Math.max(0, Math.min(cards.getItemCount() - 1, movingIndex + d));
        if (to != movingIndex) {
            cards.move(movingIndex, to);
            movingIndex = to;
            grid.scrollToPosition(to);
            final int target = to;
            grid.post(() -> {
                RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(target);
                if (vh != null) vh.itemView.requestFocus();
            });
        }
        return true;
    }

    private void launch(AppEntry app) {
        try {
            startActivity(app.launchIntent());
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Cannot launch " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            closeSector();
            return true;     // a launcher never "exits"
        }
        return super.onKeyDown(keyCode, e);
    }

    @Override public void onBackPressed() { closeSector(); }

    /**
     * Moves the highlight ourselves (the same focus search Android would do) and plays the cursor
     * sound. Consuming the key stops Android adding its own system navigation sound on top, so the
     * launcher's sound level stays in charge here. Android's system sounds are on for other apps
     * (Settings), mapped to the same cursor sound by the firmware.
     */
    private boolean moveFocus(View focused, int code) {
        if (focused == null) return false;
        int dir = code == KeyEvent.KEYCODE_DPAD_UP ? View.FOCUS_UP
                : code == KeyEvent.KEYCODE_DPAD_DOWN ? View.FOCUS_DOWN
                : code == KeyEvent.KEYCODE_DPAD_LEFT ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
        View next = focused.focusSearch(dir);
        if (next != null && next != focused && next.requestFocus(dir)) sfx.play(Sfx.CURSOR);
        return true;
    }

    private static boolean isArrow(int code) {
        return code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN
                || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
    }
    private static boolean isOk(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A;
    }

    /**
     * Every key counts as activity for the idle slow-down / screensaver, even inside an app grid.
     * Sounds outside the orbit menu are played here (the orbit menu plays its own UP/DOWN/SELECT):
     * CURSOR when the grid focus or a moving card actually moves, SELECT for OK, BACK when Back closes something.
     */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        // The key that woke the box from sleep: swallow its press and release.
        if (swallowWakeKey && e.getAction() == KeyEvent.ACTION_DOWN) {
            swallowWakeKey = false;
            swallowingCode = e.getKeyCode();
            return true;
        }
        if (swallowingCode != -1 && e.getKeyCode() == swallowingCode) {
            if (e.getAction() == KeyEvent.ACTION_UP) swallowingCode = -1;
            return true;
        }
        if (map != null) map.poke();
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (movingIndex >= 0) {
            int before = movingIndex;
            if (handleMoveKey(e)) {
                if (down) {
                    if (isArrow(code)) { if (movingIndex != before) sfx.play(Sfx.CURSOR); }
                    else if (e.getRepeatCount() == 0) sfx.play(code == KeyEvent.KEYCODE_BACK ? Sfx.BACK : Sfx.SELECT);
                }
                return true;
            }
        }
        if (down && panel.getVisibility() == View.VISIBLE) {
            if (isArrow(code)) return moveFocus(getCurrentFocus(), code);
            if (e.getRepeatCount() == 0) {
                if (isOk(code)) sfx.play(Sfx.SELECT);
                else if (code == KeyEvent.KEYCODE_BACK) sfx.play(Sfx.BACK);
            }
        }
        return super.dispatchKeyEvent(e);
    }
}
