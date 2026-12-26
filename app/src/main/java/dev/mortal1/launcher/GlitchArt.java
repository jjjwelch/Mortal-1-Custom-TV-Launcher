package dev.mortal1.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import java.util.Random;

/**
 * Artwork for apps the icon pack doesn't cover, drawn in the same spirit as the pack: a 320x180
 * transparent banner with the app's mark and name, a red/cyan channel split and a faded
 * reflection underneath. Everything is generated from the app's own icon and label at runtime.
 */
final class GlitchArt {
    static final int W = 320, H = 180;
    private static final int RED = 0xFFFF2E55, CYAN = 0xFF2EF2FF;

    private GlitchArt() {}

    /** Clean (un-split) logo: icon + name, centred on the banner's middle like the pack's own art (measured: median centre 0.50 of the height). */
    static Bitmap logo(Context c, AppEntry app) {
        if (IconPack.PACK.equals(app.component.getPackageName())) return packLogo();
        Drawable icon = null;
        PackageManager pm = c.getPackageManager();
        try { icon = pm.getActivityIcon(app.component); } catch (Exception ignored) {}
        if (icon == null) icon = pm.getDefaultActivityIcon();

        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.WHITE);
        tp.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        String name = app.label.length() > 22 ? app.label.substring(0, 21) + "…" : app.label;

        int iconSize = 58, gap = 10, maxText = W - 24 - iconSize - gap;
        float ts = 40;
        tp.setTextSize(ts);
        while (tp.measureText(name) > maxText && ts > 16) { ts -= 1; tp.setTextSize(ts); }
        float textW = Math.min(tp.measureText(name), maxText);
        float total = iconSize + gap + textW;
        float left = (W - total) / 2f, midY = 90;

        Bitmap ib = markOf(icon, iconSize);
        cv.drawBitmap(ib, left, midY - iconSize / 2f, null);
        ib.recycle();

        Paint.FontMetrics fm = tp.getFontMetrics();
        float baseline = midY - (fm.ascent + fm.descent) / 2f;
        cv.save();
        cv.clipRect(left + iconSize + gap, 0, W, H);
        cv.drawText(name, left + iconSize + gap, baseline, tp);
        cv.restore();
        return b;
    }

    /**
     * The app's mark without its tile: for adaptive icons only the foreground layer is drawn
     * (scaled so its safe zone fills the box), so there's no square/squircle background. If that
     * foreground turns out to be dark (made for a light tile, would vanish on space), or the icon
     * isn't adaptive, the whole icon is used, clipped to a soft squircle.
     */
    private static Bitmap markOf(Drawable icon, int size) {
        if (icon instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) icon).getForeground() != null) {
            Drawable fg = ((AdaptiveIconDrawable) icon).getForeground();
            Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            int pad = Math.round(size * 0.25f);            // 108dp layer, 72dp safe zone
            fg.setBounds(-pad, -pad, size + pad, size + pad);
            fg.draw(c);
            if (visibleOnDark(b)) return b;
            b.recycle();
        }
        Bitmap ib = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas ic = new Canvas(ib);
        Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
        ic.drawRoundRect(new RectF(0, 0, size, size), size * 0.24f, size * 0.24f, mask);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        Bitmap raw = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, size, size);
        icon.draw(new Canvas(raw));
        ic.drawBitmap(raw, 0, 0, mask);
        raw.recycle();
        return ib;
    }

    /** True if the opaque pixels are bright enough to read on a near-black background. */
    private static boolean visibleOnDark(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        long luma = 0, n = 0;
        for (int c : px) {
            int a = c >>> 24;
            if (a < 128) continue;
            luma += (299 * ((c >> 16) & 255) + 587 * ((c >> 8) & 255) + 114 * (c & 255)) / 1000;
            n++;
        }
        return n > px.length / 25 && luma / n > 70;
    }

    /** Custom art for the Glitch Reflections app itself: a "G//R" wordmark, no tile. */
    private static Bitmap packLogo() {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.WHITE);
        tp.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        tp.setTextSize(62);
        String mark = "G//R";
        Paint.FontMetrics fm = tp.getFontMetrics();
        float markW = tp.measureText(mark);
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setColor(Color.WHITE);
        sp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        sp.setTextSize(15);
        sp.setLetterSpacing(0.18f);
        String l1 = "GLITCH", l2 = "REFLECTIONS";
        float subW = sp.measureText(l2), gap = 14;
        float left = (W - markW - gap - subW) / 2f, midY = 90;
        cv.drawText(mark, left, midY - (fm.ascent + fm.descent) / 2f, tp);
        // a thin "scan" cut through the mark
        Paint cut = new Paint();
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        cv.drawRect(left, midY + 4, left + markW, midY + 7, cut);
        float sx = left + markW + gap;
        cv.drawText(l1, sx, midY - 4, sp);
        cv.drawText(l2, sx, midY + 15, sp);
        return b;
    }

    static final int REFL_TOP = 122;          // mirror line right under the logo (rows ~61-119)

    /** The logo flipped under itself and faded out. Made once per app. */
    static Bitmap reflection(Bitmap logo) {
        Bitmap refl = Bitmap.createBitmap(W, H - REFL_TOP, Bitmap.Config.ARGB_8888);
        Canvas rc = new Canvas(refl);
        rc.save();
        rc.scale(1, -1);
        rc.drawBitmap(logo, 0, -(REFL_TOP - 2), null);     // logo row 120 lands on the mirror line
        rc.restore();
        Paint fade = new Paint();
        fade.setShader(new LinearGradient(0, 0, 0, 46, 0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        rc.drawRect(0, 0, W, H - REFL_TOP, fade);
        return refl;
    }

    /** Final banner: reflection + split channels + logo, optionally cut into shifted bands (a glitch frame). */
    static void compose(Canvas out, Bitmap logo, Bitmap refl, float split, float[] slices) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        out.drawBitmap(refl, 0, REFL_TOP, p);
        if (slices == null) {
            drawSplit(out, logo, split, 0, 0, H, p);
        } else {
            int bands = slices.length;
            for (int i = 0; i < bands; i++) {
                int y0 = i * REFL_TOP / bands, y1 = (i + 1) * REFL_TOP / bands;
                drawSplit(out, logo, split, slices[i], y0, y1, p);
            }
        }
    }

    private static void drawSplit(Canvas out, Bitmap logo, float split, float dx, int y0, int y1, Paint p) {
        out.save();
        out.clipRect(0, y0, W, y1);
        p.setColorFilter(new PorterDuffColorFilter(RED & 0xB3FFFFFF, PorterDuff.Mode.SRC_IN));
        out.drawBitmap(logo, dx - split, 0, p);
        p.setColorFilter(new PorterDuffColorFilter(CYAN & 0xB3FFFFFF, PorterDuff.Mode.SRC_IN));
        out.drawBitmap(logo, dx + split, 0, p);
        p.setColorFilter(null);
        out.drawBitmap(logo, dx, 0, p);
        out.restore();
    }

    /** Static thumbnail (what unfocused cards show). */
    static Drawable thumbnail(Context c, Bitmap logo) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Bitmap refl = reflection(logo);
        compose(new Canvas(b), logo, refl, 1.5f, null);
        refl.recycle();
        return new BitmapDrawable(c.getResources(), b);
    }

    /** Focused-card animation: a short burst of interference, then a two-second clean hold. */
    static final class Animated extends Drawable implements Animatable, Runnable {
        private static final long BURST = 520, HOLD = 2000, FRAME = 50;
        private final Bitmap logo, refl;
        private final Bitmap frame = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        private final Canvas fc = new Canvas(frame);
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Random rnd = new Random();
        private final float[] slices = new float[7];
        private long start;
        private boolean running;

        Animated(Bitmap logo) { this.logo = logo; this.refl = reflection(logo); renderClean(); }

        private void renderClean() {
            frame.eraseColor(0);
            compose(fc, logo, refl, 1.5f, null);
        }

        private void renderGlitch(float strength) {
            frame.eraseColor(0);
            for (int i = 0; i < slices.length; i++)
                slices[i] = rnd.nextInt(3) == 0 ? (rnd.nextFloat() * 2 - 1) * 14 * strength : 0;
            compose(fc, logo, refl, 2 + rnd.nextFloat() * 6 * strength, slices);
        }

        @Override public void run() {
            if (!running) return;
            long t = (SystemClock.uptimeMillis() - start) % (BURST + HOLD);
            if (t < BURST) {
                renderGlitch(1f - t / (float) BURST * 0.6f);
                scheduleSelf(this, SystemClock.uptimeMillis() + FRAME);
            } else {
                renderClean();
                scheduleSelf(this, SystemClock.uptimeMillis() + (BURST + HOLD - t));
            }
            invalidateSelf();
        }

        @Override public void start() {
            if (running) return;
            running = true;
            start = SystemClock.uptimeMillis();
            run();
        }

        @Override public void stop() {
            running = false;
            unscheduleSelf(this);
            renderClean();
            invalidateSelf();
        }

        @Override public boolean isRunning() { return running; }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            c.drawBitmap(frame, null, b, paint);
        }

        @Override public int getIntrinsicWidth() { return W; }
        @Override public int getIntrinsicHeight() { return H; }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
