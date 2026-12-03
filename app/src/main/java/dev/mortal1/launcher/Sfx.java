package dev.mortal1.launcher;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;

/**
 * Interface sounds, preloaded into a SoundPool so they start the instant a key is pressed.
 * UP / DOWN: the orbit menu only. CURSOR: moving in every other menu (grids, dialogs). SELECT: OK/Enter.
 * BACK: Back/Return. Played as media (USAGE_GAME) so Do Not Disturb doesn't silence them.
 * Can be switched off from the sound button under the Settings gear; the choice is saved.
 */
final class Sfx {
    static final int UP = 0, DOWN = 1, CURSOR = 2, SELECT = 3, BACK = 4;
    private static final int[] RES = {R.raw.sfx_up, R.raw.sfx_down, R.raw.sfx_cursor, R.raw.sfx_select, R.raw.sfx_back};
    private static final float VOLUME = 1f;
    private static final long MIN_GAP_MS = 45;        // holding a direction key repeats ~20/s; don't stack sounds

    private final SoundPool pool;
    private final android.content.SharedPreferences prefs;
    private boolean enabled;
    private final int[] ids = new int[RES.length];
    private final long[] lastAt = new long[RES.length];

    Sfx(Context c) {
        prefs = c.getSharedPreferences("sfx", Context.MODE_PRIVATE);
        enabled = prefs.getBoolean("enabled", true);
        pool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        for (int i = 0; i < RES.length; i++) ids[i] = pool.load(c, RES[i], 1);
    }

    boolean isEnabled() { return enabled; }

    void setEnabled(boolean on) {
        enabled = on;
        prefs.edit().putBoolean("enabled", on).apply();
    }

    void play(int which) {
        if (!enabled) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastAt[which] < MIN_GAP_MS) return;
        lastAt[which] = now;
        pool.play(ids[which], VOLUME, VOLUME, 1, 0, 1f);
    }

    void release() { pool.release(); }
}
