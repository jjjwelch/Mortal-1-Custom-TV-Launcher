package dev.mortal1.launcher;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.SystemClock;

/**
 * Interface sounds, preloaded into a SoundPool so they start the instant a key is pressed.
 * UP / DOWN: the orbit menu only. CURSOR: moving in every other menu (grids, dialogs). SELECT: OK/Enter.
 * BACK: Back/Return. Played as media (USAGE_GAME) so Do Not Disturb doesn't silence them.
 * Volume is set with the sound button under the Settings gear: each press steps
 * low (1) -> medium (2) -> high (3) -> off (0) -> low ... The choice is saved.
 */
final class Sfx {
    static final int UP = 0, DOWN = 1, CURSOR = 2, SELECT = 3, BACK = 4;
    private static final int[] RES = {R.raw.sfx_up, R.raw.sfx_down, R.raw.sfx_cursor, R.raw.sfx_select, R.raw.sfx_back};
    static final int LEVELS = 3;
    // perceived loudness roughly doubles per step
    private static final float[] VOLUME = {0f, 0.125f, 0.25f, 0.5f};
    private static final long MIN_GAP_MS = 45;        // holding a direction key repeats ~20/s; don't stack sounds

    private final SoundPool pool;
    private final android.content.SharedPreferences prefs;
    private int level;
    private final int[] ids = new int[RES.length];
    private final long[] lastAt = new long[RES.length];

    Sfx(Context c) {
        prefs = c.getSharedPreferences("sfx", Context.MODE_PRIVATE);
        // older builds saved an on/off switch
        level = prefs.getInt("level", prefs.getBoolean("enabled", true) ? LEVELS : 0);
        pool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        for (int i = 0; i < RES.length; i++) ids[i] = pool.load(c, RES[i], 1);
    }

    boolean isEnabled() { return level > 0; }

    /** 0 = off, 1..3 = low, medium, high. */
    int level() { return level; }

    /** Next setting: off -> 1 -> 2 -> 3 -> off. Returns the new level. */
    int stepLevel() {
        level = (level + 1) % (LEVELS + 1);
        prefs.edit().putInt("level", level).apply();
        return level;
    }

    void play(int which) {
        // re-read: the launcher and the Settings sound service share this setting
        level = prefs.getInt("level", level);
        if (level <= 0) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastAt[which] < MIN_GAP_MS) return;
        lastAt[which] = now;
        float v = VOLUME[level];
        pool.play(ids[which], v, v, 1, 0, 1f);
    }

    void release() { pool.release(); }
}
