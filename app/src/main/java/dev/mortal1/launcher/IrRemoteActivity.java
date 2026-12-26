package dev.mortal1.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings > IR remote: map any NEC IR remote's buttons through the box's built-in receiver.
 * Opened from the entry the launcher adds to Android TV Settings (partner customization).
 *
 * The firmware's m1irmapd decodes every remote and writes each code to /data/misc/mortal1/ir_last
 * ("seq usercode scancode stock"). Here a button is picked, the next code from a remote that isn't
 * the box's own becomes its mapping, and mappings are saved to files/irmap.txt
 * ("usercode scancode linuxkey id"), which m1irmapd re-reads whenever it changes.
 */
public class IrRemoteActivity extends Activity implements IrRemoteView.Host {
    private static final File LAST = new File("/data/misc/mortal1/ir_last");
    private static final File READY = new File("/data/misc/mortal1/ir_ready");
    private static final long LISTEN_MS = 10_000;

    /** button id -> "usercode scancode" (hex) */
    private final Map<String, String> mapping = new LinkedHashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Sfx sfx;
    private OrbitMenuView sky;
    private IrRemoteView view;
    private String baseline = "";
    private long swallowUntil;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            checkForCode();
            if (view.mode == IrRemoteView.Mode.LISTEN) {
                if (SystemClock.uptimeMillis() > view.listenUntil) {
                    view.mode = IrRemoteView.Mode.BROWSE;
                    view.message = "Nothing received - is it an NEC remote pointed at the box?";
                    view.invalidate();
                } else {
                    handler.postDelayed(this, 60);
                }
            }
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        sfx = new Sfx(this);
        load();
        FrameLayout root = new FrameLayout(this);
        sky = new OrbitMenuView(this);              // the launcher's sky behind the panels, as in Settings
        sky.setMenuHidden(true);
        sky.setFocusable(false);
        root.addView(sky);
        view = new IrRemoteView(this, this);
        root.addView(view);
        setContentView(root);
        view.requestFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        sky.setBackgrounded(false);
        sky.setRunning(true);
        view.invalidate();
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(poll);
        if (view.mode == IrRemoteView.Mode.LISTEN) view.mode = IrRemoteView.Mode.BROWSE;
        sky.setRunning(false);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        sfx.release();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        // keys from a remote press that was just captured (an old mapping firing) are ignored
        if (SystemClock.uptimeMillis() < swallowUntil && e.getKeyCode() != KeyEvent.KEYCODE_BACK) return true;
        if (view.mode == IrRemoteView.Mode.LISTEN && e.getAction() == KeyEvent.ACTION_DOWN) {
            if (checkForCode()) return true;         // the press was the remote being learned
        }
        return super.dispatchKeyEvent(e);
    }

    // ------------------------------------------------------------ learning

    private String readLast() {
        try { return new String(Files.readAllBytes(LAST.toPath()), StandardCharsets.US_ASCII).trim(); }
        catch (IOException | SecurityException e) { return ""; }
    }

    /** If a new code from another remote has arrived while listening, map it. */
    private boolean checkForCode() {
        if (view.mode != IrRemoteView.Mode.LISTEN) return false;
        String last = readLast();
        if (last.isEmpty() || last.equals(baseline)) return false;
        baseline = last;
        String[] f = last.split("\\s+");
        if (f.length < 3) return false;
        if (f.length >= 4 && f[3].equals("1")) {     // the box's own remote: not a new mapping
            view.message = "That's the box's own remote - use the other one.";
            view.invalidate();
            return false;
        }
        IrRemote.Button b = IrRemote.BUTTONS.get(view.focus);
        String code = f[1] + " " + f[2];
        mapping.values().remove(code);               // one remote button maps to one action
        mapping.put(b.id, code);
        save();
        swallowUntil = SystemClock.uptimeMillis() + 700;
        view.mode = IrRemoteView.Mode.DONE;
        view.doneAt = SystemClock.uptimeMillis();
        view.message = null;
        sfx.play(Sfx.SELECT);
        view.invalidate();
        return true;
    }

    @Override public void onSelect(int index) {
        if (!helperRunning()) { sfx.play(Sfx.SELECT); view.message = "The IR remote helper isn't running."; view.invalidate(); return; }
        sfx.play(Sfx.SELECT);
        baseline = readLast();
        view.mode = IrRemoteView.Mode.LISTEN;
        view.listenUntil = SystemClock.uptimeMillis() + LISTEN_MS;
        view.message = null;
        handler.removeCallbacks(poll);
        handler.post(poll);
        view.invalidate();
    }

    @Override public void onClear(int index) {
        mapping.remove(IrRemote.BUTTONS.get(index).id);
        save();
        sfx.play(Sfx.BACK);
        view.message = "Cleared";
        view.invalidate();
    }

    @Override public void onClearAll() {
        mapping.clear();
        save();
        sfx.play(Sfx.BACK);
        view.invalidate();
    }

    @Override public void onBack() {
        sfx.play(Sfx.BACK);
        finish();
    }

    // ------------------------------------------------------------ storage

    private File mapFile() { return new File(getFilesDir(), "irmap.txt"); }

    private void load() {
        mapping.clear();
        try {
            for (String line : Files.readAllLines(mapFile().toPath(), StandardCharsets.US_ASCII)) {
                String[] f = line.trim().split("\\s+");
                if (f.length >= 4) mapping.put(f[3], f[0] + " " + f[1]);
            }
        } catch (IOException ignored) {}
        // drop mappings for buttons no longer offered (Mute was removed), so they stop working too
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (IrRemote.Button b : IrRemote.BUTTONS) ids.add(b.id);
        if (mapping.keySet().retainAll(ids)) save();
    }

    private void save() {
        StringBuilder sb = new StringBuilder();
        for (IrRemote.Button b : IrRemote.BUTTONS) {
            String code = mapping.get(b.id);
            if (code != null) sb.append(code).append(' ').append(b.key).append(' ').append(b.id).append('\n');
        }
        File f = mapFile(), tmp = new File(getFilesDir(), "irmap.txt.tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(sb.toString().getBytes(StandardCharsets.US_ASCII));
        } catch (IOException e) { return; }
        tmp.renameTo(f);
    }

    // ------------------------------------------------------------ host

    @Override public List<IrRemote.Button> buttons() { return IrRemote.BUTTONS; }
    @Override public boolean isMapped(IrRemote.Button b) { return mapping.containsKey(b.id); }
    @Override public String mappingText(IrRemote.Button b) {
        String code = mapping.get(b.id);
        if (code == null) return "";
        String[] f = code.split(" ");
        return "Remote " + f[0].toUpperCase() + "  ·  button " + f[1].toUpperCase();
    }
    @Override public boolean helperRunning() { return READY.exists(); }
    @Override public void sound(int which) { sfx.play(which); }
}
