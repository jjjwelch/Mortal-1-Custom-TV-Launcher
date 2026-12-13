package dev.mortal1.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.view.KeyEvent;
import android.view.View;

import java.io.BufferedReader;
import java.io.FileReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Main menu: the edge of a sun on the left with the sectors strung along one of its orbits (the focused one
 * rides the middle of the arc), a big HUD reticle on the right describing the focused sector, and
 * the clock and live telemetry in a glowing HUD frame.
 *
 * Static layers (space, sun) are rendered once into bitmaps; per frame only lines, arcs and text
 * are drawn, at ~30 fps, which the Mali-450 handles comfortably.
 */
final class OrbitMenuView extends View {
    interface Listener { void onSectorChosen(String sector); }

    static final int CYAN = 0xFF3FF7FF, MAGENTA = 0xFFFF3B6B, DIM = 0x993FF7FF;
    private static final int ICE = 0xFFCFEFFF, ORANGE = 0xFFFFB347;

    private static final class Item { String name; int count; }

    private final List<Item> items = new ArrayList<>();
    private int focus = 0;
    private float scroll = 0;            // eased toward focus
    private long focusChangedAt = 0;

    // Idle slow-down: after IDLE_AFTER with no input the animation eases to IDLE_SPEED and redraws
    // less often (less GPU work and heat); any key eases it straight back to full speed.
    private static final long IDLE_AFTER = 10 * 60 * 1000L;
    private static final float IDLE_SPEED = 0.2f;
    private long lastInput = SystemClock.uptimeMillis(), lastFrame = 0;
    private float speed = 1f, animTime = 0f;

    private boolean backgrounded, menuHidden;

    /** An app grid is open over us: hide the selector, reticle and readout but keep animating at full speed. */
    void setMenuHidden(boolean h) { menuHidden = h; invalidate(); }

    private Runnable onScreensaver;
    private boolean saverWasOn;
    void setOnScreensaver(Runnable r) { onScreensaver = r; }
    private float uiAlpha = 1f;
    // Reticle: 75% of its earlier size (0.255 h), with its left edge kept where it was (0.504 w - 0.255 h)
    // so it stays joined to the menu's connector line.
    private static final float RETICLE_Y = 0.49f, RETICLE_R = 0.255f * 0.75f * 1.15f;   // fractions of height (75%, then +15%)
    private static float reticleX(int w, int h) { return w * 0.504f - h * 0.255f + h * RETICLE_R; }
    private static final int RETICLE_TEXT = 0xFF5FD6EE;   // the colour the inner rotating arcs used to be

    // Reticle portrait: a planet or moon behind the sector name, changing every 10 s (cross-fade).
    private static final long BODY_PERIOD = 10_000, BODY_FADE = 900;
    private static final float BODY_OPACITY = 0.55f;
    // Portraits are painted pixel by pixel (slow on the box), so: painted at a modest resolution and drawn
    // scaled up (they're soft and see-through anyway), saved to the app's cache folder once painted, the
    // current + next one are always prepared (even while hidden behind an app grid), and after start-up a
    // low-priority thread paints the whole set to disk so later loads are near-instant.
    private static final int BODY_RES = 300;                       // painted size cap (px)
    private static final String BODY_CACHE_VER = "v2";
    private final android.util.LruCache<String, Bitmap> bodyCache = new android.util.LruCache<>(4);
    private final java.util.Set<String> bodyPending = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private final java.util.concurrent.ExecutorService bodyExec = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.ExecutorService bodyWarm = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "body-warmup");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private boolean warmStarted;
    private final Paint bodyPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Path bodyClip = new Path();
    private final RectF bodyDst = new RectF();

    private java.io.File bodyFile(String name, int res) {
        java.io.File dir = new java.io.File(getContext().getCacheDir(), "bodies");
        dir.mkdirs();
        return new java.io.File(dir, name + "_" + res + "_" + BODY_CACHE_VER + ".png");
    }

    /** From the disk cache, or painted (and saved). Runs off the UI thread. */
    private Bitmap loadOrPaint(String name, int res) {
        java.io.File f = bodyFile(name, res);
        if (f.exists()) {
            Bitmap b = android.graphics.BitmapFactory.decodeFile(f.getPath());
            if (b != null) return b;
        }
        Bitmap b = BodyArt.render(name, res);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (Exception ignored) {}
        return b;
    }

    /** The portrait, or null while it is still loading/painting. */
    private Bitmap body(String name) {
        Bitmap b = bodyCache.get(name);
        if (b == null && bodyPending.add(name)) {
            bodyExec.execute(() -> {
                Bitmap made = loadOrPaint(name, BODY_RES);
                post(() -> { bodyPending.remove(name); bodyCache.put(name, made); invalidate(); });
            });
        }
        if (!warmStarted) {
            warmStarted = true;
            bodyWarm.execute(() -> {
                for (String n : BodyArt.ORDER) {
                    if (bodyFile(n, BODY_RES).exists()) continue;
                    Bitmap made = loadOrPaint(n, BODY_RES);
                    made.recycle();
                }
            });
        }
        return b;
    }

    private void drawBody(Canvas c, Bitmap b, float cx, float cy, int size, float alpha) {
        bodyPaint.setAlpha((int) (255 * alpha));
        bodyDst.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f);
        c.drawBitmap(b, null, bodyDst, bodyPaint);
    }

    private static String bodyAt(long ms) {
        return BodyArt.ORDER[(int) ((ms / BODY_PERIOD) % BodyArt.ORDER.length)];
    }

   // reticle centre, fraction of screen width (user's mock-up)
    private float menuFade = 1f;     // 0 while the gear is selected / Settings is open
    // Screensaver: once idle (10 min), everything that doesn't move fades away (stars, sun, rings,
    // frame, text, menu); only the planets, moons and asteroids keep drifting. Any key brings it back.
    private float still = 1f;
    private final Paint fadePaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    /** Behind a see-through app (Settings): run at idle speed until we're in front again. */
    void setBackgrounded(boolean b) {
        backgrounded = b;
        if (!b) poke();
        invalidate();
    }

    /** Call on any user input. */
    void poke() {
        boolean wasIdle = speed < 0.99f;
        lastInput = SystemClock.uptimeMillis();
        if (wasIdle && running) invalidate();
    }
    private Listener listener;
    private boolean running;

    private final float dp;
    private Bitmap space, planet;
    private float pcx, pcy, pr;          // planet centre and radius (screen px)
    private float planetScale;           // planet bitmap is rendered at reduced size

    private final float[] starX, starY, starZ, starPhase;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final SimpleDateFormat clock24 = new SimpleDateFormat("HH:mm", Locale.US);
    private final SimpleDateFormat clock12 = new SimpleDateFormat("h:mm", Locale.US);
    private final SimpleDateFormat ampm = new SimpleDateFormat("a", Locale.US);
    private final SimpleDateFormat date = new SimpleDateFormat("EEEE MMMM d yyyy", Locale.US);   // Monday November 30 2026
    private final Random rnd = new Random();

    private String telemetry = "";
    private long telemetryAt = 0;

    OrbitMenuView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        setFocusable(true);
        setFocusableInTouchMode(true);
        Random r = new Random(2049);
        int n = 90;
        starX = new float[n]; starY = new float[n]; starZ = new float[n]; starPhase = new float[n];
        for (int i = 0; i < n; i++) {
            starX[i] = r.nextFloat(); starY[i] = r.nextFloat();
            starZ[i] = 0.25f + r.nextFloat() * 0.75f;
            starPhase[i] = r.nextFloat() * 6.283f;
        }
        text.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        mono.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeCap(Paint.Cap.ROUND);     // "glow" = a wide, faint stroke under the sharp one (no blur: cheap on Mali)
    }

    void setListener(Listener l) { listener = l; }

    // Settings button beside the clock: reached with UP from the top sector, left with DOWN.
    private Runnable settingsAction;
    private boolean gearFocused;
    private long gearFocusedAt;
    // Sound button under the gear: turns the interface sounds on/off. Corner loop going down:
    // ... ALL APPS -> gear -> sound -> first sector (and the reverse going up).
    private boolean soundFocused;
    private long soundFocusedAt;
    private boolean cornerFocused() { return gearFocused || soundFocused; }
    void setSettingsAction(Runnable r) { settingsAction = r; }
    private Sfx sfx;
    void setSfx(Sfx s) { sfx = s; }
    private void sound(int which) { if (sfx != null) sfx.play(which); }

    // Network symbol left of the clock: Wi-Fi fan with 0-3 lit arcs, an Ethernet port, or a crossed-out fan.
    private static final int NET_NONE = -1, NET_ETHERNET = -2;
    private int netState = NET_NONE;                     // NET_NONE, NET_ETHERNET, or Wi-Fi level 0..3
    private long netAt = 0;
    private boolean btConnected;

    void setSectors(List<String> names, List<Integer> counts) {
        String focused = items.isEmpty() ? null : items.get(focus).name;
        items.clear();
        for (int i = 0; i < names.size(); i++) {
            Item it = new Item(); it.name = names.get(i); it.count = counts.get(i); items.add(it);
            if (it.name.equals(focused)) focus = i;
        }
        if (focus >= items.size()) focus = 0;
        scroll = focus;
        invalidate();
    }

    void setRunning(boolean run) {
        running = run;
        if (run) { poke(); postInvalidateOnAnimation(); }   // coming back from an app grid counts as input
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        space = null; planet = null;
        pr = h * 0.62f;
        pcx = -w * 0.288f;           // only the sun's edge shows; the menu orbit runs just right of it
        pcy = h * 0.5f;
    }

    // ------------------------------------------------------------------ static layers

    /** Plain black sky with sharp stars, at full resolution (no clouds, no blur). */
    private void buildSpace(int w, int h) {
        space = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(space);
        c.drawColor(0xFF000000);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(77);
        int n = (int) (w * h / 2600f);                  // ~800 stars at 1080p
        // no fixed star may sit on an orbit line (it would look like a planet stuck on the ring)
        float[] rings = SolarSystem.ringRadii(orbitR(), (w - pcx) * 0.97f);
        float clear = 3f * dp;
        for (int i = 0; i < n; i++) {
            float b = r.nextFloat();
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            boolean big = r.nextFloat() >= 0.92f;
            float d = (float) Math.hypot(x - pcx, y - pcy);
            boolean onRing = false;
            for (float rr : rings) if (Math.abs(d - rr) < clear) { onRing = true; break; }
            if (onRing) continue;
            q.setColor(Color.argb(60 + (int) (b * b * 195), 225, 235, 255));
            c.drawCircle(x, y, big ? 0.85f * dp : 0.6f * dp, q);
        }
    }

    /** The sun's limb (only a sliver is on screen) with granulation and a static corona. Rendered once. */
    private void buildPlanet(int w, int h) {
        planetScale = 0.5f;
        float rim = pr * 1.12f;
        int bw = (int) ((pcx + rim) * planetScale) + 2, bh = (int) (h * planetScale) + 2;
        if (bw <= 0) return;
        planet = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(planet);
        float cx = pcx * planetScale, cy = pcy * planetScale, R = pr * planetScale;
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);

        // corona
        // glow reaches 0.11 sun radii past the edge (was 0.45: shrunk to a quarter)
        float k = 1f / 1.1125f, span = 1f - k;
        q.setShader(new RadialGradient(cx, cy, R * 1.1125f,
                new int[]{0x00000000, 0xCCFFC060, 0x66FF9A30, 0x22FF7A20, 0x00FF6010},
                new float[]{0f, k, k + span * 0.19f, k + span * 0.52f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.1125f, q);

        // body, with limb darkening toward the edge
        q.setShader(new RadialGradient(cx, cy, R,
                new int[]{0xFFFFF8E0, 0xFFFFF2C8, 0xFFFFD06A, 0xFFFF9A2A, 0xFFE2541A},
                new float[]{0f, 0.82f, 0.92f, 0.975f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, q);
        q.setShader(null);

        // granulation and a few darker spots on the visible edge
        c.save();
        path.reset();
        path.addCircle(cx, cy, R, Path.Direction.CW);
        c.clipPath(path);
        Random r = new Random(9);
        for (int i = 0; i < 900; i++) {
            double a = (r.nextDouble() - 0.5) * 2.2;                 // only the right-hand side is visible
            float d = R * (0.80f + r.nextFloat() * 0.20f);
            float x = (float) (cx + Math.cos(a) * d), y = (float) (cy + Math.sin(a) * d);
            q.setColor(r.nextBoolean() ? Color.argb(40, 255, 255, 235) : Color.argb(35, 200, 80, 10));
            c.drawCircle(x, y, R * (0.004f + r.nextFloat() * 0.01f), q);
        }
        for (int i = 0; i < 4; i++) {
            double a = (r.nextDouble() - 0.5) * 1.6;
            float d = R * (0.90f + r.nextFloat() * 0.07f);
            q.setColor(0x55902A08);
            c.drawCircle((float) (cx + Math.cos(a) * d), (float) (cy + Math.sin(a) * d), R * (0.008f + r.nextFloat() * 0.012f), q);
        }
        c.restore();
    }

    private RadialGradient coronaPulse;

    /** A soft corona that breathes, drawn over the static sun each frame. */
    private void drawCorona(Canvas c, float t) {
        if (coronaPulse == null) {
            float k = 1f / 1.075f;
            coronaPulse = new RadialGradient(pcx, pcy, pr * 1.075f,
                    new int[]{0x00000000, 0x00000000, 0x88FFB050, 0x00FF8030}, new float[]{0f, k * 0.995f, k, 1f}, Shader.TileMode.CLAMP);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(coronaPulse);
        p.setAlpha((int) ((140 + 110 * Math.sin(t * 1.3)) * still));
        c.drawCircle(pcx, pcy, pr * 1.075f, p);
        p.setShader(null);
        p.setAlpha(255);
    }

    // ------------------------------------------------------------------ frame

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (space == null) buildSpace(w, h);
        if (planet == null) buildPlanet(w, h);
        long nowMs = SystemClock.uptimeMillis();
        boolean saver = !backgrounded && nowMs - lastInput > IDLE_AFTER;
        if (saver && !saverWasOn && onScreensaver != null) post(onScreensaver);
        saverWasOn = saver;
        boolean idle = backgrounded || saver;
        float stillTarget = saver ? 0f : 1f;
        still += (stillTarget - still) * (saver ? 0.015f : 0.25f);   // ~10 s fade out (at idle fps), quick fade in
        if (Math.abs(stillTarget - still) < 0.01f) still = stillTarget;
        float target = idle ? IDLE_SPEED : 1f;
        speed += (target - speed) * (idle ? 0.02f : 0.12f);       // drift down slowly, bounce back quickly
        if (Math.abs(target - speed) < 0.005f) speed = target;
        if (lastFrame != 0) animTime += Math.min(0.2f, (nowMs - lastFrame) / 1000f) * speed;
        lastFrame = nowMs;
        float t = animTime;

        c.drawColor(Color.BLACK);
        if (still > 0f) { fadePaint.setAlpha((int) (255 * still)); c.drawBitmap(space, 0, 0, fadePaint); }
        drawStars(c, w, h, t);
        if (planet != null) {
            if (still > 0f) {
                fadePaint.setAlpha((int) (255 * still));
                c.save(); c.scale(1 / planetScale, 1 / planetScale); c.drawBitmap(planet, 0, 0, fadePaint); c.restore();
                drawCorona(c, t);
            }
        }

        scroll += (focus - scroll) * 0.22f;
        if (Math.abs(focus - scroll) < 0.002f) scroll = focus;

        drawOrbits(c, w, h, t);
        // menu + reticle fade out while the gear is selected or Settings is open over us
        float fadeTarget = (cornerFocused() || backgrounded || menuHidden) ? 0f : 1f;
        menuFade += (fadeTarget - menuFade) * 0.25f;
        if (Math.abs(fadeTarget - menuFade) < 0.01f) menuFade = fadeTarget;
        float uiTarget = (cornerFocused() || backgrounded || menuHidden) ? 0f : still;
        uiAlpha += (uiTarget - uiAlpha) * 0.25f;
        if (Math.abs(uiTarget - uiAlpha) < 0.01f) uiAlpha = uiTarget;
        if (uiAlpha > 0f) {
            int layer = uiAlpha < 1f ? c.saveLayerAlpha(0, 0, w, h, (int) (255 * uiAlpha)) : -1;
            drawItems(c, w, h, t);
            if (!items.isEmpty()) drawReticle(c, w, h, t);
            if (layer >= 0) c.restoreToCount(layer);
        }
        if (still > 0f) {
            int fl = still < 1f ? c.saveLayerAlpha(0, 0, w, h, (int) (255 * still)) : -1;
            drawFrame(c, w, h, t);
            if (fl >= 0) c.restoreToCount(fl);
        }

        if (running) postInvalidateDelayed(speed < 0.5f ? 100 : 33);   // ~10 fps when idle
    }

    private void drawStars(Canvas c, int w, int h, float t) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        for (int i = 0; i < starX.length; i++) {
            float x = (starX[i] - t * 0.003f * starZ[i]) % 1f;
            if (x < 0) x += 1f;
            float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.7f + starZ[i]) + starPhase[i]);
            p.setColor(Color.argb((int) (220 * starZ[i] * tw * still), 230, 240, 255));
            c.drawCircle(x * w, starY[i] * h, (0.5f + starZ[i]) * dp * 0.55f, p);
        }
    }

    private float orbitR() { return pr * 1.32f; }     // Mercury's ring
    /** The menu's own arc (no ring drawn), centred by eye between the sun's glow (1.1125 R) and Mercury's ring (1.32 R). */
    private float menuR() { return pr * 1.171f; }
    private float step() { return (getHeight() * 0.118f) / menuR(); }

    private final SolarSystem solar = new SolarSystem();

    /** Planet rings (Mercury's is the menu ring), then the planets and their moons travelling on them. */
    private void drawOrbits(Canvas c, int w, int h, float t) {
        float plutoR = (w - pcx) * 0.97f;                     // Pluto's ring just inside the right edge
        if (still > 0f) solar.drawRings(c, p, pcx, pcy, orbitR(), plutoR, dp, still);
        solar.drawBelt(c, p, pcx, pcy, orbitR(), plutoR, w, h, dp, t);
        long wallNow = System.currentTimeMillis();
        body(bodyAt(wallNow));                                     // keep current + next ready, even while hidden
        body(bodyAt(wallNow + BODY_PERIOD));
        solar.setHighlight(bodyAt(wallNow), uiAlpha);
        solar.drawPlanets(c, p, pcx, pcy, orbitR(), plutoR, h, dp, t);
        p.setShader(null);
    }

    private void drawItems(Canvas c, int w, int h, float t) {
        float R = menuR(), st = step(), ir = h * 0.034f;
        for (int i = 0; i < items.size(); i++) {
            float off = i - scroll;
            double a = off * st;
            if (Math.abs(a) > 0.78) continue;
            float fade = (float) Math.max(0, 1 - Math.pow(Math.abs(a) / 0.78, 2.2));
            float x = (float) (pcx + Math.cos(a) * R), y = (float) (pcy + Math.sin(a) * R);
            boolean f = i == focus && !cornerFocused();
            Item it = items.get(i);
            int alpha = (int) (255 * fade);

            // highlight bar behind the focused label (fades out to the right)
            float lx = x + ir + 16 * dp;
            // where this row meets the reticle's ring (the bar and connector stop there)
            float rcx = reticleX(w, h), rcy = h * RETICLE_Y, rR = h * RETICLE_R;
            float lineY = y - ir * 0.95f, dyR = lineY - rcy;
            float ringX = Math.abs(dyR) < rR ? rcx - (float) Math.sqrt(rR * rR - dyR * dyR) : rcx - rR;
            float barEnd = Math.min(x + w * 0.30f, ringX);
            if (f) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(x, 0, barEnd, 0, 0x664A6F80, 0x004A6F80, Shader.TileMode.CLAMP));
                rect.set(x, y - ir * 0.95f, barEnd, y + ir * 0.95f);
                c.drawRect(rect, p);
                p.setShader(null);
                p.setColor(CYAN);
                // connector: runs from the selected item exactly to the reticle's ring
                c.drawRect(x, lineY, ringX, lineY + 1.2f * dp, p);
            }

            // selected: the same glitch as the Settings button, a ~0.5 s burst of red/cyan split copies every 2.5 s
            boolean burst = f && (SystemClock.uptimeMillis() - focusChangedAt) % 2520 < 520;
            if (burst) {
                float j = 5 * dp;
                float dx1 = (rnd.nextFloat() - 0.5f) * 2 * j, dx2 = (rnd.nextFloat() - 0.5f) * 2 * j;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2f * dp);
                p.setColor(0xB3FF2E55);
                c.drawCircle(x + dx1, y, ir, p);
                Glyphs.draw(c, it.name, x + dx1, y + (rnd.nextFloat() - 0.5f) * 2 * dp, ir * 0.55f, 0xB3FF2E55, 1.8f * dp, p, path, rect);
                p.setColor(0xB32EF2FF);
                c.drawCircle(x + dx2, y, ir, p);
                Glyphs.draw(c, it.name, x + dx2, y + (rnd.nextFloat() - 0.5f) * 2 * dp, ir * 0.55f, 0xB32EF2FF, 1.8f * dp, p, path, rect);
            }

            // icon disc
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb((int) (200 * fade), 6, 18, 26));
            c.drawCircle(x, y, ir, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((f ? 2f : 1.3f) * dp);
            p.setColor(f ? CYAN : Color.argb((int) (170 * fade), 170, 220, 235));
            c.drawCircle(x, y, ir, p);
            if (f) {
                glow.setColor(0x443FF7FF);
                glow.setStrokeWidth(7 * dp);
                c.drawCircle(x, y, ir, glow);
                // rotating tick segments around the focused disc
                p.setStrokeWidth(2 * dp);
                rect.set(x - ir * 1.35f, y - ir * 1.35f, x + ir * 1.35f, y + ir * 1.35f);
                float rot = (t * 60) % 360;
                c.drawArc(rect, rot, 50, false, p);
                c.drawArc(rect, rot + 180, 50, false, p);
            }
            float gx = burst && rnd.nextInt(3) == 0 ? (rnd.nextFloat() - 0.5f) * 4 * dp : 0;
            Glyphs.draw(c, it.name, x + gx, y, ir * 0.55f, f ? CYAN : Color.argb(alpha, 140, 225, 240), 1.6f * dp, p, path, rect);

            // label
            text.setTextAlign(Paint.Align.LEFT);
            text.setLetterSpacing(0.06f);
            text.setTextSize((f ? 0.040f : 0.031f) * h);
            text.setColor(f ? Color.WHITE : Color.argb((int) (200 * fade), 200, 225, 235));
            String label = it.name.toUpperCase(Locale.US);
            if (burst) glitchText(c, label, lx, y + text.getTextSize() * 0.35f);
            else c.drawText(label, lx, y + text.getTextSize() * 0.35f, text);
        }
    }

    /** Label drawn as red/cyan split copies at random offsets: a brief interference flash. */
    private void glitchText(Canvas c, String s, float x, float y) {
        int col = text.getColor();
        float j = 6 * dp;
        text.setColor(0xB3FF2E55);
        c.drawText(s, x - rnd.nextFloat() * j, y + (rnd.nextFloat() - 0.5f) * 2 * dp, text);
        text.setColor(0xB32EF2FF);
        c.drawText(s, x + rnd.nextFloat() * j, y + (rnd.nextFloat() - 0.5f) * 2 * dp, text);
        text.setColor(col);
        c.drawText(s, x + (rnd.nextFloat() - 0.5f) * 3 * dp, y, text);
    }

    private void drawReticle(Canvas c, int w, int h, float t) {
        Item it = items.get(focus);
        float cx = reticleX(w, h), cy = h * RETICLE_Y, R = h * RETICLE_R;

        // portrait behind everything else in the reticle, cross-fading to the next body every 10 s
        long nowWall = System.currentTimeMillis();
        int size = (int) (R * 2 * 0.97f);
        String cur = bodyAt(nowWall), next = bodyAt(nowWall + BODY_PERIOD);
        long into = nowWall % BODY_PERIOD;

        c.save();
        bodyClip.reset();
        bodyClip.addCircle(cx, cy, size / 2f, Path.Direction.CW);
        c.clipPath(bodyClip);
        Bitmap bc = body(cur);
        if (into < BODY_FADE) {
            Bitmap bp = body(bodyAt(nowWall - BODY_PERIOD));
            float k = into / (float) BODY_FADE;
            if (bp != null) drawBody(c, bp, cx, cy, size, BODY_OPACITY * (1 - k));
            if (bc != null) drawBody(c, bc, cx, cy, size, BODY_OPACITY * k);
        } else if (bc != null) {
            drawBody(c, bc, cx, cy, size, BODY_OPACITY);
        }
        c.restore();

        float since = (SystemClock.uptimeMillis() - focusChangedAt) / 1000f;
        float pulse = Math.min(1f, since / 0.45f);              // 0 right after a focus change

        p.setStyle(Paint.Style.STROKE);
        p.setShader(null);
        // main ring
        p.setStrokeWidth(1.4f * dp);
        p.setColor(0xCC9FE9FF);
        c.drawCircle(cx, cy, R, p);
        glow.setColor(0x283FF7FF);
        glow.setStrokeWidth(9 * dp);
        c.drawCircle(cx, cy, R, glow);

        // scan ring that expands after each focus change
        if (pulse < 1f) {
            p.setStrokeWidth(2 * dp);
            p.setColor(Color.argb((int) (200 * (1 - pulse)), 63, 247, 255));
            c.drawCircle(cx, cy, R * (0.3f + 0.9f * pulse), p);
        }

        // sector name, widely spaced, one or two lines
        text.setTextAlign(Paint.Align.CENTER);
        text.setLetterSpacing(0.45f);
        String name = it.name.toUpperCase(Locale.US);
        String[] lines = name.contains(" ") ? name.split(" ", 2) : new String[]{name};
        // not confined to the ring: full size, centred on it
        float ts = h * (lines.length == 1 ? 0.058f : 0.050f);
        text.setTextSize(ts);
        text.setColor(Color.argb((int) (255 * (0.4f + 0.6f * pulse)), Color.red(RETICLE_TEXT), Color.green(RETICLE_TEXT), Color.blue(RETICLE_TEXT)));
        float y0 = cy - (lines.length - 1) * ts * 0.65f + ts * 0.35f;
        for (int i = 0; i < lines.length; i++) {
            float ly = y0 + i * ts * 1.3f;
            if (pulse < 0.6f) {
                text.setColor(0x99FF2E55); c.drawText(lines[i], cx - (1 - pulse) * 8 * dp, ly, text);
                text.setColor(0x992EF2FF); c.drawText(lines[i], cx + (1 - pulse) * 8 * dp, ly, text);
                text.setColor(RETICLE_TEXT);
            }
            c.drawText(lines[i], cx, ly, text);
        }
    }

    private static String longest(String[] a) {
        String best = "";
        for (String s : a) if (s.length() > best.length()) best = s;
        return best;
    }

    /** Glowing rounded frame with notched sides, and the HUD text inside it. */
    private void drawFrame(Canvas c, int w, int h, float t) {
        float m = h * 0.03f, r = h * 0.05f, notch = h * 0.04f;   // m: inset for the text inside the frame
        float stroke = 1.6f * dp;
        float fm = 1f + stroke / 2f;                     // frame line's outer edge sits 1 px from the screen edge
        float L = fm, T = fm, Rr = w - fm, B = h - fm;
        path.reset();
        path.moveTo(L + r, T);
        path.lineTo(Rr - r, T);
        path.quadTo(Rr, T, Rr, T + r);
        path.lineTo(Rr, h * 0.30f);
        path.lineTo(Rr - notch, h * 0.34f);
        path.lineTo(Rr - notch, h * 0.66f);
        path.lineTo(Rr, h * 0.70f);
        path.lineTo(Rr, B - r);
        path.quadTo(Rr, B, Rr - r, B);
        path.lineTo(L + r, B);
        path.quadTo(L, B, L, B - r);
        path.lineTo(L, h * 0.70f);
        path.lineTo(L + notch, h * 0.66f);
        path.lineTo(L + notch, h * 0.34f);
        path.lineTo(L, h * 0.30f);
        path.lineTo(L, T + r);
        path.quadTo(L, T, L + r, T);
        glow.setColor(0x333FF7FF);
        glow.setStrokeWidth(8 * dp);
        c.drawPath(path, glow);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setColor(0xFFBFF6FF);
        c.drawPath(path, p);

        // top-right corner: settings gear in the corner, clock to its left, date under the clock
        long now = System.currentTimeMillis();
        if (now - telemetryAt > 3000) { telemetry = readTelemetry(); telemetryAt = now; }
        if (now - netAt > 3000) { netState = readNetwork(); btConnected = readBluetooth(); netAt = now; }
        float gx = w - h * 0.06f, gy = h * 0.0625f;
        float rx = settingsAction != null ? gx - h * 0.054f : w - h * 0.05f;
        float clockBase = h * 0.069f;
        text.setTextAlign(Paint.Align.RIGHT);
        text.setLetterSpacing(0.05f);
        text.setTextSize(h * 0.05f);
        text.setColor(Color.WHITE);
        // 12-hour clock with a small AM/PM after the time
        Date nowD = new Date(now);
        if (false) {                                     // always 12-hour (AM/PM), as requested
            c.drawText(clock24.format(nowD), rx, clockBase, text);
        } else {
            mono.setTextAlign(Paint.Align.RIGHT);
            mono.setTextSize(h * 0.022f);
            mono.setColor(CYAN);
            String ap = ampm.format(nowD);
            c.drawText(ap, rx, clockBase, mono);
            String hm = clock12.format(nowD);
            float clockRight = rx - mono.measureText(ap) - h * 0.012f;
            c.drawText(hm, clockRight, clockBase, text);
            float nx = clockRight - text.measureText(hm) - h * 0.026f;
            drawNetwork(c, nx, clockBase, h);
            if (btConnected) drawBluetooth(c, nx - h * 0.04f, clockBase, h);
        }
        if (settingsAction != null) {
            drawCornerButton(c, gx, gy, h, gearFocused, gearFocusedAt, "System", "SETTINGS");
            int lv = sfx == null ? Sfx.LEVELS : sfx.level();
            drawCornerButton(c, gx, h * 0.17f, h, soundFocused, soundFocusedAt,
                    lv > 0 ? "Sound" + lv : "SoundOff", lv > 0 ? "SOUND " + lv : "SOUND OFF");
        }
        mono.setTextAlign(Paint.Align.RIGHT);
        mono.setTextSize(h * 0.019f);
        mono.setColor(ORANGE);
        c.drawText(date.format(nowD), rx, h * 0.104f, mono);
        // bottom-right corner: live telemetry
        if (menuFade > 0f) {                             // hides with the menu while Settings is up
            mono.setColor(Color.argb((int) (Color.alpha(DIM) * menuFade), Color.red(DIM), Color.green(DIM), Color.blue(DIM)));
            c.drawText(telemetry, w - h * 0.051f, h * 0.979f, mono);
        }

    }

    /**
     * Corner buttons (Settings gear, sound on/off): a glyph in a disc. Focused, it gets a glowing cyan
     * ring, a caption and the launcher's glitch: a burst of red/cyan split copies for ~0.5 s, then a 2 s hold.
     */
    private void drawCornerButton(Canvas c, float x, float y, int h, boolean focused, long focusedAt,
                                  String glyph, String caption) {
        float r = h * 0.03f;
        float t = (SystemClock.uptimeMillis() - focusedAt) / 1000f;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(focused ? 0xE6061620 : 0x99061620);
        c.drawCircle(x, y, r, p);
        if (!focused) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.3f * dp);
            p.setColor(0xAA9FE9FF);
            c.drawCircle(x, y, r, p);
            Glyphs.draw(c, glyph, x, y, r * 0.6f, 0xCC8CE1F0, 1.6f * dp, p, path, rect);
            return;
        }
        long since = SystemClock.uptimeMillis() - focusedAt;
        boolean burst = since % 2520 < 520;
        if (burst) {
            float j = 5 * dp;
            float dx1 = (rnd.nextFloat() - 0.5f) * 2 * j, dx2 = (rnd.nextFloat() - 0.5f) * 2 * j;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f * dp);
            p.setColor(0xB3FF2E55);
            c.drawCircle(x + dx1, y, r, p);
            Glyphs.draw(c, glyph, x + dx1, y + (rnd.nextFloat() - 0.5f) * 2 * dp, r * 0.6f, 0xB3FF2E55, 1.8f * dp, p, path, rect);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f * dp);
            p.setColor(0xB32EF2FF);
            c.drawCircle(x + dx2, y, r, p);
            Glyphs.draw(c, glyph, x + dx2, y + (rnd.nextFloat() - 0.5f) * 2 * dp, r * 0.6f, 0xB32EF2FF, 1.8f * dp, p, path, rect);
        }
        glow.setColor(0x443FF7FF);
        glow.setStrokeWidth(7 * dp);
        c.drawCircle(x, y, r, glow);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f * dp);
        p.setColor(CYAN);
        c.drawCircle(x, y, r, p);
        rect.set(x - r * 1.35f, y - r * 1.35f, x + r * 1.35f, y + r * 1.35f);
        float rot = (t * 60) % 360;
        c.drawArc(rect, rot, 50, false, p);
        c.drawArc(rect, rot + 180, 50, false, p);
        float ox = burst && rnd.nextInt(3) == 0 ? (rnd.nextFloat() - 0.5f) * 4 * dp : 0;
        Glyphs.draw(c, glyph, x + ox, y, r * 0.6f, Color.WHITE, 1.8f * dp, p, path, rect);
        mono.setTextAlign(Paint.Align.CENTER);
        mono.setTextSize(h * 0.016f);
        mono.setColor(CYAN);
        c.drawText(caption, x + ox, y + r * 1.35f + h * 0.025f, mono);
    }

    /** Wi-Fi level 0..3, NET_ETHERNET, or NET_NONE when there's no connection. */
    @SuppressWarnings("deprecation")
    private int readNetwork() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            if (nc == null) return NET_NONE;
            if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return NET_ETHERNET;
            if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                WifiManager wm = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                int rssi = wm.getConnectionInfo().getRssi();
                return Math.max(0, Math.min(3, WifiManager.calculateSignalLevel(rssi, 4)));
            }
            return NET_ETHERNET;                         // any other wired/bridged link: show it as connected
        } catch (Exception e) {
            return NET_NONE;
        }
    }

    /** Network symbol, centred on x, sitting on the clock's baseline. */
    private void drawNetwork(Canvas c, float x, float base, int h) {
        float s = h * 0.0272f;                           // symbol height (80% of the clock's cap height)
        float k = 0.8f;                                  // line weights scaled to match
        final int on = CYAN, off = 0x403FC8E0;
        p.setShader(null);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (netState == NET_ETHERNET) {
            // a port: square outline with a tab on top and three pins
            float half = s * 0.42f, top = base - s * 0.78f, bot = base;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f * k * dp);
            p.setColor(on);
            path.reset();
            path.moveTo(x - half, bot);
            path.lineTo(x - half, top + s * 0.22f);
            path.lineTo(x - half * 0.5f, top + s * 0.22f);
            path.lineTo(x - half * 0.5f, top);
            path.lineTo(x + half * 0.5f, top);
            path.lineTo(x + half * 0.5f, top + s * 0.22f);
            path.lineTo(x + half, top + s * 0.22f);
            path.lineTo(x + half, bot);
            path.close();
            c.drawPath(path, p);
            for (int i = -1; i <= 1; i++)
                c.drawLine(x + i * half * 0.45f, bot - s * 0.18f, x + i * half * 0.45f, bot - s * 0.36f, p);
            p.setStrokeCap(Paint.Cap.BUTT);
            return;
        }
        // Wi-Fi fan: a dot plus three arcs, opening upward from the dot
        float cy = base - s * 0.08f;
        boolean connected = netState >= 0;
        p.setStyle(Paint.Style.FILL);
        p.setColor(connected ? on : off);
        c.drawCircle(x, cy, 1.9f * k * dp, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f * k * dp);
        for (int i = 1; i <= 3; i++) {
            float r = s * (0.32f * i);
            rect.set(x - r, cy - r, x + r, cy + r);
            p.setColor(connected && netState >= i ? on : off);
            c.drawArc(rect, 225, 90, false, p);
        }
        if (!connected) {                                // crossed out
            p.setColor(ORANGE);
            p.setStrokeWidth(1.8f * k * dp);
            c.drawLine(x - s * 0.5f, cy - s * 0.95f, x + s * 0.5f, cy + s * 0.05f, p);
        }
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    /** True when any Bluetooth device (remote, keyboard, headphones, speaker...) is connected. */
    @android.annotation.SuppressLint("MissingPermission")    // checked just below
    private boolean readBluetooth() {
        try {
            Context ctx = getContext();
            if (android.os.Build.VERSION.SDK_INT >= 31
                    && ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                return false;
            BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter a = bm == null ? null : bm.getAdapter();
            if (a == null || !a.isEnabled()) return false;
            // headset 1, A2DP 2, HID host 4 (remotes, keyboards, gamepads), hearing aid 21, LE audio 22
            for (int prof : new int[]{1, 2, 4, 21, 22})
                if (a.getProfileConnectionState(prof) == BluetoothProfile.STATE_CONNECTED) return true;
        } catch (Exception ignored) {}
        return false;
    }

    /** Bluetooth rune, same height as the network symbol, centred on x, sitting on the clock's baseline. */
    private void drawBluetooth(Canvas c, float x, float base, int h) {
        float s = h * 0.0272f, k = 0.8f;
        float top = base - s * 0.98f, bot = base + s * 0.02f, mid = (top + bot) / 2f, half = (bot - top) / 2f;
        float wx = half * 0.5f;
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(1.8f * k * dp);
        p.setColor(CYAN);
        path.reset();
        path.moveTo(x - wx, mid - half * 0.5f);
        path.lineTo(x + wx, mid + half * 0.5f);
        path.lineTo(x, bot);
        path.lineTo(x, top);
        path.lineTo(x + wx, mid - half * 0.5f);
        path.lineTo(x - wx, mid + half * 0.5f);
        c.drawPath(path, p);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.MITER);
    }

    /** CPU temperature and free memory; anything unreadable is simply left out. */
    private String readTelemetry() {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader("/sys/class/thermal/thermal_zone0/temp"))) {
            int milli = Integer.parseInt(br.readLine().trim());
            sb.append("CORE TEMP: ").append(milli / 1000).append("°C   ");
        } catch (Exception ignored) {}
        try {
            ActivityManager am = (ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            sb.append("MEM FREE: ").append(mi.availMem >> 20).append(" MB");
        } catch (Exception ignored) {}
        return sb.toString();
    }

    // ------------------------------------------------------------------ input

    private static boolean isOk(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_BUTTON_A;
    }

    private void focusCorner(boolean gear, boolean sound) {
        long now = SystemClock.uptimeMillis();
        if (gear && !gearFocused) gearFocusedAt = now;
        if (sound && !soundFocused) soundFocusedAt = now;
        gearFocused = gear;
        soundFocused = sound;
        focusChangedAt = now;
        invalidate();
    }

    /**
     * ▲▼ loop: sectors top to bottom, then the gear, then the sound button, then back to the first
     * sector (reverse going up). OK on the gear opens Settings; OK on the sound button toggles sounds.
     * Back on either corner button goes back to the selector, on Video Apps.
     */
    @Override public boolean onKeyDown(int keyCode, KeyEvent e) {
        poke();
        if (items.isEmpty()) return super.onKeyDown(keyCode, e);
        boolean up = keyCode == KeyEvent.KEYCODE_DPAD_UP, down = keyCode == KeyEvent.KEYCODE_DPAD_DOWN;
        boolean ok = isOk(keyCode) && e.getRepeatCount() == 0;
        boolean side = keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
        if ((gearFocused || soundFocused) && keyCode == KeyEvent.KEYCODE_BACK) {
            // Back from the corner buttons returns to the selector, on Video Apps
            if (e.getRepeatCount() == 0) {
                sound(Sfx.BACK);
                focusCorner(false, false);
                int v = 0;
                for (int i = 0; i < items.size(); i++) if (Sectors.VIDEO.equals(items.get(i).name)) { v = i; break; }
                jumpTo(v);
            }
            return true;
        }
        if (gearFocused) {
            if (down) { sound(Sfx.DOWN); focusCorner(false, true); return true; }
            if (up) { sound(Sfx.UP); focusCorner(false, false); jumpTo(items.size() - 1); return true; }
            if (ok) { sound(Sfx.SELECT); if (settingsAction != null) settingsAction.run(); return true; }
            if (side || isOk(keyCode)) return true;
            return super.onKeyDown(keyCode, e);
        }
        if (soundFocused) {
            if (up) { sound(Sfx.UP); focusCorner(true, false); return true; }
            if (down) { sound(Sfx.DOWN); focusCorner(false, false); jumpTo(0); return true; }
            if (ok) {
                if (sfx != null) sfx.stepLevel();           // off -> 1 -> 2 -> 3 -> off
                sound(Sfx.SELECT);                       // previews the new volume (silent when off)
                soundFocusedAt = SystemClock.uptimeMillis();   // replay the glitch as confirmation
                invalidate();
                return true;
            }
            if (side || isOk(keyCode)) return true;
            return super.onKeyDown(keyCode, e);
        }
        boolean corner = settingsAction != null;
        if (up) {
            if (focus == 0 && corner) { sound(Sfx.UP); focusCorner(false, true); return true; }
            if (focus > 0) sound(Sfx.UP);
            return move(-1);
        }
        if (down) {
            if (focus == items.size() - 1 && corner) { sound(Sfx.DOWN); focusCorner(true, false); return true; }
            if (focus < items.size() - 1) sound(Sfx.DOWN);
            return move(1);
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) return true;
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || isOk(keyCode)) {
            if (e.getRepeatCount() == 0) {
                sound(Sfx.SELECT);
                if (listener != null) listener.onSectorChosen(items.get(focus).name);
            }
            return true;
        }
        return super.onKeyDown(keyCode, e);
    }

    /** Focus a list item directly; the orbit glides there. */
    private void jumpTo(int i) {
        focus = i;
        focusChangedAt = SystemClock.uptimeMillis();
        invalidate();
    }

    private boolean move(int d) {
        int n = Math.max(0, Math.min(items.size() - 1, focus + d));
        if (n != focus) {
            focus = n;
            focusChangedAt = SystemClock.uptimeMillis();
            invalidate();
        }
        return true;
    }
}
