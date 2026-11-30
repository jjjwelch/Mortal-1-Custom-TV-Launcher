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
 * Main menu: a planet on the left with the sectors strung along one of its orbits (the focused one
 * rides the middle of the arc), a big HUD reticle on the right describing the focused sector, a
 * radar with one blip per app, and live telemetry in a glowing HUD frame.
 *
 * Static layers (space, planet) are rendered once into bitmaps; per frame only lines, arcs and text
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
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Locale.US);
    private final SimpleDateFormat date = new SimpleDateFormat("EEE dd MMM yyyy", Locale.US);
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
        if (run) postInvalidateOnAnimation();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        space = null; planet = null;
        pr = h * 0.62f;
        pcx = -w * 0.10f;
        pcy = h * 0.5f;
    }

    // ------------------------------------------------------------------ static layers

    private void buildSpace(int w, int h) {
        space = Bitmap.createBitmap(Math.max(1, w / 2), Math.max(1, h / 2), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(space);
        float bw = space.getWidth(), bh = space.getHeight();
        c.drawColor(0xFF02060B);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(77);
        // grey-teal nebula clouds, densest to the right where the reticle sits
        int[] tints = {0x2A6C8C96, 0x22305A6E, 0x1E8AA6B0, 0x1A1E3A55, 0x18503A6A};
        for (int i = 0; i < 26; i++) {
            float x = bw * (0.35f + r.nextFloat() * 0.75f), y = bh * r.nextFloat();
            float rad = bw * (0.08f + r.nextFloat() * 0.22f);
            int col = tints[r.nextInt(tints.length)];
            q.setShader(new RadialGradient(x, y, rad, col, col & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, q);
        }
        q.setShader(null);
        for (int i = 0; i < 700; i++) {                 // fixed background stars
            q.setColor(Color.argb(40 + r.nextInt(150), 220, 235, 255));
            c.drawCircle(r.nextFloat() * bw, r.nextFloat() * bh, r.nextFloat() < 0.93f ? 0.5f : 1.0f, q);
        }
        q.setShader(new LinearGradient(0, bh * 0.8f, 0, bh, 0x00000000, 0x88000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, q);
    }

    /** Ocean world with cloud bands, lit from the right, with an atmosphere rim. Only the visible slice is rendered. */
    private void buildPlanet(int w, int h) {
        planetScale = 0.5f;
        float rim = pr * 1.08f;
        int bw = (int) ((pcx + rim) * planetScale) + 2, bh = (int) (h * planetScale) + 2;
        if (bw <= 0) return;
        planet = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(planet);
        float cx = pcx * planetScale, cy = pcy * planetScale, R = pr * planetScale;
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);

        // atmosphere halo
        q.setShader(new RadialGradient(cx, cy, R * 1.08f,
                new int[]{0x00000000, 0x00000000, 0x6648C8FF, 0x00000000},
                new float[]{0f, 0.90f, 0.93f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R * 1.08f, q);

        c.save();
        path.reset();
        path.addCircle(cx, cy, R, Path.Direction.CW);
        c.clipPath(path);
        q.setShader(new RadialGradient(cx + R * 0.5f, cy - R * 0.2f, R * 1.3f,
                new int[]{0xFF2B6E8A, 0xFF143A52, 0xFF071725}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, q);
        q.setShader(null);
        Random r = new Random(9);
        // land masses: clusters of dark-sand blobs
        for (int k = 0; k < 9; k++) {
            float ax = cx + (r.nextFloat() * 1.6f - 0.8f) * R, ay = cy + (r.nextFloat() * 1.6f - 0.8f) * R;
            for (int i = 0; i < 40; i++) {
                q.setColor(Color.argb(28 + r.nextInt(30), 120 + r.nextInt(40), 120 + r.nextInt(30), 100 + r.nextInt(30)));
                float s = R * (0.02f + r.nextFloat() * 0.09f);
                c.drawCircle(ax + (r.nextFloat() - 0.5f) * R * 0.45f, ay + (r.nextFloat() - 0.5f) * R * 0.35f, s, q);
            }
        }
        // swirling cloud bands
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 70; i++) {
            q.setColor(Color.argb(30 + r.nextInt(70), 235, 245, 255));
            q.setStrokeWidth(R * (0.008f + r.nextFloat() * 0.03f));
            float y = cy + (r.nextFloat() * 2 - 1) * R;
            float x = cx + (r.nextFloat() * 2 - 1) * R;
            float len = R * (0.1f + r.nextFloat() * 0.5f);
            rect.set(x - len, y - len * 0.25f, x + len, y + len * 0.25f);
            c.drawArc(rect, r.nextFloat() * 360, 40 + r.nextFloat() * 120, false, q);
        }
        q.setStyle(Paint.Style.FILL);
        // night side: darker away from the light (the light is to the right)
        q.setShader(new LinearGradient(cx - R, 0, cx + R, 0,
                new int[]{0xF0000000, 0x99000000, 0x00000000, 0x00000000}, new float[]{0f, 0.45f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, q);
        // limb brightening on the lit edge
        q.setShader(new RadialGradient(cx, cy, R, new int[]{0x00000000, 0x00000000, 0x5596E6FF},
                new float[]{0f, 0.86f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, q);
        c.restore();
    }

    // ------------------------------------------------------------------ frame

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (space == null) buildSpace(w, h);
        if (planet == null) buildPlanet(w, h);
        float t = SystemClock.uptimeMillis() / 1000f;

        c.save(); c.scale(2f, 2f); c.drawBitmap(space, 0, 0, bmp); c.restore();
        drawStars(c, w, h, t);
        if (planet != null) {
            c.save(); c.scale(1 / planetScale, 1 / planetScale); c.drawBitmap(planet, 0, 0, bmp); c.restore();
        }

        scroll += (focus - scroll) * 0.22f;
        if (Math.abs(focus - scroll) < 0.002f) scroll = focus;

        drawOrbits(c, w, h, t);
        drawItems(c, w, h, t);
        if (!items.isEmpty()) {
            drawReticle(c, w, h, t);
            drawRadar(c, w, h, t);
        }
        drawFrame(c, w, h, t);

        if (running) postInvalidateDelayed(33);
    }

    private void drawStars(Canvas c, int w, int h, float t) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        for (int i = 0; i < starX.length; i++) {
            float x = (starX[i] - t * 0.003f * starZ[i]) % 1f;
            if (x < 0) x += 1f;
            float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.7f + starZ[i]) + starPhase[i]);
            p.setColor(Color.argb((int) (220 * starZ[i] * tw), 230, 240, 255));
            c.drawCircle(x * w, starY[i] * h, (0.5f + starZ[i]) * dp * 0.7f, p);
        }
    }

    private float orbitR() { return pr * 1.16f; }
    private float step() { return (getHeight() * 0.118f) / orbitR(); }

    private void drawOrbits(Canvas c, int w, int h, float t) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * dp);
        float[] rs = {1.08f, 1.16f, 1.42f, 1.78f};
        int[] al = {0x40, 0x90, 0x38, 0x22};
        for (int i = 0; i < rs.length; i++) {
            p.setColor(Color.argb(al[i], 200, 230, 245));
            c.drawCircle(pcx, pcy, pr * rs[i], p);
        }
        // a satellite crawling along the outer orbit
        double a = -0.9 + (t * 0.03) % 1.8;
        float sx = (float) (pcx + Math.cos(a) * pr * 1.42f), sy = (float) (pcy + Math.sin(a) * pr * 1.42f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(CYAN);
        c.drawCircle(sx, sy, 2.5f * dp, p);
    }

    private void drawItems(Canvas c, int w, int h, float t) {
        float R = orbitR(), st = step(), ir = h * 0.034f;
        for (int i = 0; i < items.size(); i++) {
            float off = i - scroll;
            double a = off * st;
            if (Math.abs(a) > 0.78) continue;
            float fade = (float) Math.max(0, 1 - Math.pow(Math.abs(a) / 0.78, 2.2));
            float x = (float) (pcx + Math.cos(a) * R), y = (float) (pcy + Math.sin(a) * R);
            boolean f = i == focus;
            Item it = items.get(i);
            int alpha = (int) (255 * fade);

            // highlight bar behind the focused label (fades out to the right)
            float lx = x + ir + 16 * dp;
            if (f) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(x, 0, x + w * 0.30f, 0, 0x664A6F80, 0x004A6F80, Shader.TileMode.CLAMP));
                rect.set(x, y - ir * 0.95f, x + w * 0.30f, y + ir * 0.95f);
                c.drawRect(rect, p);
                p.setShader(null);
                p.setColor(CYAN);
                c.drawRect(x, y - ir * 0.95f, x + w * 0.30f, y - ir * 0.95f + 1.2f * dp, p);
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
            Glyphs.draw(c, it.name, x, y, ir * 0.55f, f ? CYAN : Color.argb(alpha, 140, 225, 240), 1.6f * dp, p, path, rect);

            // label
            text.setTextAlign(Paint.Align.LEFT);
            text.setLetterSpacing(0.06f);
            text.setTextSize((f ? 0.040f : 0.031f) * h);
            text.setColor(f ? Color.WHITE : Color.argb((int) (200 * fade), 200, 225, 235));
            String label = it.name.toUpperCase(Locale.US);
            if (f && SystemClock.uptimeMillis() - focusChangedAt < 260) glitchText(c, label, lx, y + text.getTextSize() * 0.35f);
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
        float cx = w * 0.655f, cy = h * 0.49f, R = h * 0.255f;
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

        // tick arc on the outside, slowly turning
        float rot = t * 6;
        p.setStrokeWidth(1.6f * dp);
        p.setColor(0xCC9FE9FF);
        for (int k = 0; k < 64; k++) {
            double a = Math.toRadians(rot - 40 + k * 3.4);
            float r0 = R * 1.06f, r1 = R * (k % 8 == 0 ? 1.15f : 1.11f);
            c.drawLine((float) (cx + Math.cos(a) * r0), (float) (cy + Math.sin(a) * r0),
                    (float) (cx + Math.cos(a) * r1), (float) (cy + Math.sin(a) * r1), p);
        }
        // a second, shorter tick arc opposite, counter-rotating
        for (int k = 0; k < 18; k++) {
            double a = Math.toRadians(-rot * 1.6 + 150 + k * 3.4);
            float r0 = R * 1.06f, r1 = R * 1.10f;
            c.drawLine((float) (cx + Math.cos(a) * r0), (float) (cy + Math.sin(a) * r0),
                    (float) (cx + Math.cos(a) * r1), (float) (cy + Math.sin(a) * r1), p);
        }

        // dotted inner ring with two bright travelling arcs
        float ri = R * 0.70f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x99CFEFFF);
        for (int k = 0; k < 48; k++) {
            double a = Math.toRadians(k * 7.5 + t * 4);
            c.drawCircle((float) (cx + Math.cos(a) * ri), (float) (cy + Math.sin(a) * ri), 1.3f * dp, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * dp);
        p.setColor(0xFF5FD6EE);
        rect.set(cx - ri, cy - ri, cx + ri, cy + ri);
        c.drawArc(rect, -110 - t * 25, 55, false, p);
        c.drawArc(rect, 70 - t * 25, 55, false, p);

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
        float ts = h * (lines.length == 1 ? 0.058f : 0.050f);
        text.setTextSize(ts);
        while (text.measureText(longest(lines)) > ri * 1.7f && ts > h * 0.02f) { ts -= 1; text.setTextSize(ts); }
        text.setColor(Color.argb((int) (255 * (0.4f + 0.6f * pulse)), 210, 240, 250));
        float y0 = cy - (lines.length - 1) * ts * 0.65f + ts * 0.35f;
        for (int i = 0; i < lines.length; i++) {
            float ly = y0 + i * ts * 1.3f;
            if (pulse < 0.6f) {
                text.setColor(0x99FF2E55); c.drawText(lines[i], cx - (1 - pulse) * 8 * dp, ly, text);
                text.setColor(0x992EF2FF); c.drawText(lines[i], cx + (1 - pulse) * 8 * dp, ly, text);
                text.setColor(0xFFD2F0FA);
            }
            c.drawText(lines[i], cx, ly, text);
        }

        // count badge on the lower right of the ring (like the "first look" disc)
        double ba = Math.toRadians(42);
        float bx = (float) (cx + Math.cos(ba) * R), by = (float) (cy + Math.sin(ba) * R), br = R * 0.26f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xE6061620);
        c.drawCircle(bx, by, br, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * dp);
        p.setColor(0xFFCFEFFF);
        c.drawCircle(bx, by, br, p);
        text.setLetterSpacing(0.05f);
        text.setTextSize(br * 0.80f);
        text.setColor(Color.WHITE);
        c.drawText(String.format(Locale.US, "%02d", it.count), bx, by + br * 0.18f, text);
        text.setLetterSpacing(0.25f);
        text.setTextSize(br * 0.24f);
        text.setColor(ICE);
        c.drawText(it.count == 1 ? "SYSTEM" : "SYSTEMS", bx, by + br * 0.56f, text);
    }

    private static String longest(String[] a) {
        String best = "";
        for (String s : a) if (s.length() > best.length()) best = s;
        return best;
    }

    /** Small radar: rings, crosshair, a sweeping arm and one blip per app in the focused sector. */
    private void drawRadar(Canvas c, int w, int h, float t) {
        Item it = items.get(focus);
        float cx = w * 0.885f, cy = h * 0.70f, R = h * 0.115f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x7A04121A);
        c.drawCircle(cx, cy, R, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f * dp);
        p.setColor(0x66CFEFFF);
        for (int k = 1; k <= 4; k++) c.drawCircle(cx, cy, R * k / 4f, p);
        c.drawLine(cx - R, cy, cx + R, cy, p);
        c.drawLine(cx, cy - R, cx, cy + R, p);
        float sweep = (t * 90) % 360;
        p.setStyle(Paint.Style.FILL);
        p.setShader(new android.graphics.SweepGradient(cx, cy,
                new int[]{0x003FF7FF, 0x003FF7FF, 0x663FF7FF}, new float[]{0f, 0.85f, 1f}));
        c.save();
        c.rotate(sweep, cx, cy);
        c.drawCircle(cx, cy, R, p);
        c.restore();
        p.setShader(null);
        Random r = new Random(it.name.hashCode());
        int n = Math.min(it.count, 40);
        for (int k = 0; k < n; k++) {
            double a = r.nextDouble() * Math.PI * 2;
            float d = R * (0.18f + r.nextFloat() * 0.75f);
            float bx = (float) (cx + Math.cos(a) * d), by = (float) (cy + Math.sin(a) * d);
            float deg = (float) ((Math.toDegrees(a) + 360) % 360);
            float behind = (sweep - deg + 360) % 360;              // how long since the arm passed
            float lit = Math.max(0.25f, 1f - behind / 300f);
            p.setColor(Color.argb((int) (255 * lit), 230, 250, 255));
            c.drawCircle(bx, by, 2.4f * dp, p);
        }
        // ship marker in the middle
        path.reset();
        path.moveTo(cx, cy - 6 * dp); path.lineTo(cx + 5 * dp, cy + 5 * dp); path.lineTo(cx - 5 * dp, cy + 5 * dp); path.close();
        p.setColor(Color.WHITE);
        c.drawPath(path, p);
        mono.setTextAlign(Paint.Align.CENTER);
        mono.setTextSize(h * 0.016f);
        mono.setColor(DIM);
        c.drawText("TELEMETRY LINK", cx, cy - R - 8 * dp, mono);
    }

    /** Glowing rounded frame with notched sides, and the HUD text inside it. */
    private void drawFrame(Canvas c, int w, int h, float t) {
        float m = h * 0.03f, r = h * 0.05f, notch = h * 0.04f;
        float L = m, T = m, Rr = w - m, B = h - m;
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
        p.setStrokeWidth(1.6f * dp);
        p.setColor(0xFFBFF6FF);
        c.drawPath(path, p);

        Item it = items.isEmpty() ? null : items.get(focus);
        float x = m + notch + h * 0.03f, y = m + h * 0.06f;
        // top-left: object id + range bracket
        mono.setTextAlign(Paint.Align.LEFT);
        mono.setTextSize(h * 0.026f);
        mono.setColor(CYAN);
        p.setStyle(Paint.Style.FILL);
        c.drawRect(x - h * 0.016f, y - h * 0.026f, x - h * 0.008f, y + h * 0.012f, p);
        c.drawText(String.format(Locale.US, "OBJECT ID: SECTOR-%02d [MORTAL-1]", focus + 1), x, y, mono);
        c.drawText(it == null ? "RANGE: --" : String.format(Locale.US, "RANGE: %d SYSTEMS", it.count), x, y + h * 0.035f, mono);

        // top-right: clock, date, live telemetry
        long now = System.currentTimeMillis();
        if (now - telemetryAt > 3000) { telemetry = readTelemetry(); telemetryAt = now; }
        float rx = w - m - h * 0.05f;
        text.setTextAlign(Paint.Align.RIGHT);
        text.setLetterSpacing(0.05f);
        text.setTextSize(h * 0.05f);
        text.setColor(Color.WHITE);
        c.drawText(clock.format(new Date(now)), rx, y + h * 0.01f, text);
        mono.setTextAlign(Paint.Align.RIGHT);
        mono.setTextSize(h * 0.019f);
        mono.setColor(ORANGE);
        c.drawText(date.format(new Date(now)).toUpperCase(Locale.US), rx, y + h * 0.045f, mono);
        mono.setColor(DIM);
        c.drawText(telemetry, rx, y + h * 0.075f, mono);

        // bottom: auth line + controls
        mono.setTextAlign(Paint.Align.CENTER);
        mono.setTextSize(h * 0.022f);
        mono.setColor(CYAN);
        c.drawText("USER AUTH: COMMANDER  [ACCESS GRANTED]", w * 0.62f, h - m - h * 0.045f, mono);
        mono.setTextSize(h * 0.017f);
        mono.setColor(DIM);
        c.drawText("▲ ▼  SELECT SECTOR      OK / ▶  ENTER", w * 0.62f, h - m - h * 0.015f, mono);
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

    @Override public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (items.isEmpty()) return super.onKeyDown(keyCode, e);
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:   return move(-1);
            case KeyEvent.KEYCODE_DPAD_DOWN: return move(1);
            case KeyEvent.KEYCODE_DPAD_LEFT: return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (listener != null) listener.onSectorChosen(items.get(focus).name);
                return true;
        }
        return super.onKeyDown(keyCode, e);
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
