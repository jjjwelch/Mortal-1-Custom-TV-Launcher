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
    private final IconPack pack = new IconPack();
    private GroupOverrides overrides;
    private Map<String, List<AppEntry>> sectors = Collections.emptyMap();
    private final Handler main = new Handler(Looper.getMainLooper());
    private float dp;

    private final BroadcastReceiver packagesChanged = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { reload(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        overrides = new GroupOverrides(this);
        FrameLayout root = new FrameLayout(this);

        map = new OrbitMenuView(this);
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
        grid.setLayoutManager(new GridLayoutManager(this, 4));
        grid.setClipToPadding(false);
        grid.setClipChildren(false);          // let the enlarged focused card spill over its neighbours
        grid.setPadding(0, (int) (16 * dp), 0, (int) (24 * dp));
        grid.setItemAnimator(null);
        panel.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView hint = new TextView(this);
        hint.setTypeface(Typeface.MONOSPACE);
        hint.setTextColor(OrbitMenuView.DIM);
        hint.setTextSize(10);
        hint.setGravity(Gravity.CENTER);
        hint.setText("HOLD OK/ENTER TO ADD APP TO VIDEO OR MUSIC");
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

        reload();
    }

    @Override protected void onDestroy() {
        unregisterReceiver(packagesChanged);
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        map.setBackgrounded(false);
        map.setRunning(true);
        map.setMenuHidden(panel.getVisibility() == View.VISIBLE);
        if (panel.getVisibility() != View.VISIBLE) map.requestFocus();
    }

    // Paused = something see-through (the Settings theme) is on top: keep the sky moving, slowly.
    // Stopped = fully covered: stop drawing.
    @Override protected void onPause() {
        map.setBackgrounded(true);
        super.onPause();
    }
    @Override protected void onStop() {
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
        grid.setAdapter(new AppCardAdapter(apps, pack, cardW, cardH, this::launch, this::showOptions));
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
        grid.setAdapter(null);       // releases decoded banners
        map.setMenuHidden(false);
        map.setRunning(true);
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
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.label.toUpperCase(Locale.US) + "  //  GROUPS")
                .setMultiChoiceItems(groups, checked, (d, i, on) -> checked[i] = on)
                .setPositiveButton("SAVE", (d, w) -> {
                    for (int i = 0; i < groups.length; i++) overrides.set(groups[i], app, checked[i], auto[i]);
                    reload();
                })
                .setNegativeButton("CANCEL", null)
                .show();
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

    /** Every key counts as activity for the idle slow-down / screensaver, even inside an app grid. */
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (map != null) map.poke();
        return super.dispatchKeyEvent(e);
    }
}
