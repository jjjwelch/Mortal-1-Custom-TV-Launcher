package dev.mortal1.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The navigation chart: a drifting starfield with app "sectors" laid out along a spiral.
 * Drawn with plain Canvas at ~30 fps (cheap on the Mali-450); the nebula is pre-rendered once.
 */
final class StarMapView extends View {
    interface Listener { void onSectorChosen(String sector); }

    static final int CYAN = 0xFF3FF7FF, MAGENTA = 0xFFFF3B6B, DIM = 0x993FF7FF;

    private static final class Node { String name; int count; float x, y; }

    private final List<Node> nodes = new ArrayList<>();
    private int focus = 0;
    private Listener listener;

    private final float dp;
    private final float[] starX, starY, starZ, starPhase;
    private Bitmap nebula;
    private boolean running;

    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Locale.US);

    StarMapView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        setFocusable(true);
        setFocusableInTouchMode(true);
        Random r = new Random(1984);
        int n = 170;
        starX = new float[n]; starY = new float[n]; starZ = new float[n]; starPhase = new float[n];
        for (int i = 0; i < n; i++) {
            starX[i] = r.nextFloat(); starY[i] = r.nextFloat();
            starZ[i] = 0.2f + r.nextFloat() * 0.8f;           // depth: speed + size
            starPhase[i] = r.nextFloat() * 6.283f;
        }
        starPaint.setColor(Color.WHITE);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(1.2f * dp);
        linePaint.setColor(0x553FF7FF);
        ringPaint.setStyle(Paint.Style.STROKE);
        Typeface mono = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
        labelPaint.setTypeface(mono);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        hudPaint.setTypeface(mono);
        hudPaint.setColor(DIM);
        hudPaint.setTextSize(11 * dp);
    }

    void setListener(Listener l) { listener = l; }

    /** sectors in display order, with app counts. Keeps focus on the same sector if possible. */
    void setSectors(List<String> names, List<Integer> counts) {
        String focused = nodes.isEmpty() ? null : nodes.get(focus).name;
        nodes.clear();
        for (int i = 0; i < names.size(); i++) {
            Node n = new Node(); n.name = names.get(i); n.count = counts.get(i); nodes.add(n);
            if (n.name.equals(focused)) focus = i;
        }
        if (focus >= nodes.size()) focus = 0;
        layoutNodes();
        invalidate();
    }

    String focusedSector() { return nodes.isEmpty() ? null : nodes.get(focus).name; }

    void setRunning(boolean run) {
        running = run;
        if (run) postInvalidateOnAnimation();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        nebula = null;
        layoutNodes();
    }

    /** Golden-angle spiral around a slightly off-centre core, squashed to the 16:9 safe area. */
    private void layoutNodes() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || nodes.isEmpty()) return;
        float cx = w * 0.5f, cy = h * 0.52f;
        float rx = w * 0.36f, ry = h * 0.30f;
        int n = nodes.size();
        for (int i = 0; i < n; i++) {
            Node node = nodes.get(i);
            if (i == 0) { node.x = cx; node.y = cy; continue; }
            double t = Math.sqrt(i / (double) (n - 1));
            double a = i * 2.39996 - 0.6;
            node.x = (float) (cx + Math.cos(a) * rx * t);
            node.y = (float) (cy + Math.sin(a) * ry * t);
        }
    }

    private void buildNebula(int w, int h) {
        nebula = Bitmap.createBitmap(Math.max(1, w / 2), Math.max(1, h / 2), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(nebula);
        c.drawColor(0xFF03040B);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float bw = nebula.getWidth(), bh = nebula.getHeight();
        p.setShader(new RadialGradient(bw * 0.28f, bh * 0.35f, bw * 0.45f, 0x553A0A4A, 0x0003040B, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
        p.setShader(new RadialGradient(bw * 0.75f, bh * 0.70f, bw * 0.40f, 0x44083A4A, 0x0003040B, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
        p.setShader(new LinearGradient(0, bh * 0.85f, 0, bh, 0x00000000, 0x66000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
    }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (nebula == null) buildNebula(w, h);
        c.save();
        c.scale(2f, 2f);
        c.drawBitmap(nebula, 0, 0, null);
        c.restore();

        float t = SystemClock.uptimeMillis() / 1000f;

        // stars: slow parallax drift + twinkle
        for (int i = 0; i < starX.length; i++) {
            float x = (starX[i] - t * 0.004f * starZ[i]) % 1f;
            if (x < 0) x += 1f;
            float tw = 0.55f + 0.45f * (float) Math.sin(t * (0.8f + starZ[i]) + starPhase[i]);
            starPaint.setAlpha((int) (255 * starZ[i] * tw));
            c.drawCircle(x * w, starY[i] * h, (0.6f + starZ[i] * 1.2f) * dp * 0.6f, starPaint);
        }

        // lanes between consecutive sectors, plus each back to the core
        for (int i = 1; i < nodes.size(); i++) {
            Node a = nodes.get(i - 1), b = nodes.get(i);
            c.drawLine(a.x, a.y, b.x, b.y, linePaint);
        }

        // sectors
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            boolean f = i == focus;
            float r = (f ? 13 : 8) * dp;
            nodePaint.setColor(f ? MAGENTA : CYAN);
            c.drawCircle(n.x, n.y, r * 0.45f, nodePaint);
            ringPaint.setColor(f ? CYAN : DIM);
            ringPaint.setStrokeWidth((f ? 2.2f : 1.2f) * dp);
            c.drawCircle(n.x, n.y, r, ringPaint);
            if (f) {
                float pulse = (t % 1.6f) / 1.6f;
                ringPaint.setAlpha((int) (200 * (1 - pulse)));
                c.drawCircle(n.x, n.y, r + pulse * 22 * dp, ringPaint);
                ringPaint.setAlpha(255);
            }
            labelPaint.setColor(f ? Color.WHITE : DIM);
            labelPaint.setTextSize((f ? 15 : 11) * dp);
            c.drawText(n.name.toUpperCase(Locale.US), n.x, n.y - r - 8 * dp, labelPaint);
            if (f) {
                labelPaint.setTextSize(10 * dp);
                labelPaint.setColor(CYAN);
                c.drawText(n.count + (n.count == 1 ? " SYSTEM" : " SYSTEMS") + " CHARTED", n.x, n.y + r + 18 * dp, labelPaint);
            }
        }

        // HUD
        float m = 24 * dp;
        hudPaint.setTextAlign(Paint.Align.LEFT);
        c.drawText("MORTAL-1  //  NAV CHART", m, m, hudPaint);
        hudPaint.setTextAlign(Paint.Align.RIGHT);
        c.drawText(clock.format(new Date()), w - m, m, hudPaint);
        hudPaint.setTextAlign(Paint.Align.CENTER);
        c.drawText("◀ ▶ ▲ ▼  PLOT COURSE     OK  ENTER SECTOR", w / 2f, h - m * 0.8f, hudPaint);

        if (running) postInvalidateDelayed(33);   // ~30 fps is plenty and keeps the GPU cool
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (nodes.isEmpty()) return super.onKeyDown(keyCode, e);
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:  return move(-1, 0);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return move(1, 0);
            case KeyEvent.KEYCODE_DPAD_UP:    return move(0, -1);
            case KeyEvent.KEYCODE_DPAD_DOWN:  return move(0, 1);
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (listener != null) listener.onSectorChosen(nodes.get(focus).name);
                return true;
        }
        return super.onKeyDown(keyCode, e);
    }

    /** Pick the nearest node roughly in the pressed direction. */
    private boolean move(int dx, int dy) {
        Node cur = nodes.get(focus);
        int best = -1;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < nodes.size(); i++) {
            if (i == focus) continue;
            Node n = nodes.get(i);
            float vx = n.x - cur.x, vy = n.y - cur.y;
            double along = vx * dx + vy * dy;
            if (along <= 1) continue;                          // not in that direction
            double across = Math.abs(dx != 0 ? vy : vx);
            if (across > along * 1.7) continue;                // too far off-axis
            double score = along + across * 2.2;
            if (score < bestScore) { bestScore = score; best = i; }
        }
        if (best >= 0) { focus = best; invalidate(); }
        return true;
    }
}
