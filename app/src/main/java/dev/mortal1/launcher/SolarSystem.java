package dev.mortal1.launcher;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * The planets on the menu's orbits, from real data, squeezed to fit a TV screen.
 *
 * Distances: Mercury's ring is the menu ring. Every other ring is r = rMercury * (a / aMercury)^k,
 * with k chosen so Pluto's ring lands at the right edge of the screen. That keeps every planet's
 * distance ratio, compressed by the same power (at true scale Pluto would be 100 rings out).
 *
 * Sizes: planet and moon radii are in true proportion to each other (Jupiter = 4% of screen height);
 * anything that would be smaller than about one pixel is drawn at one pixel.
 *
 * Moons: distances from their planet keep their real order and ratios, compressed with a square
 * root so Callisto and Phobos both fit; speeds follow the real orbital periods, compressed the same
 * way. Retrograde moons (Triton) go backwards. Gas giants show only their largest moons.
 *
 * Each planet travels the part of its ring that is on screen and re-enters at the top once it has
 * left at the bottom, at a speed set by its real orbital period (compressed).
 */
final class SolarSystem {
    // name, semi-major axis (AU), radius (km), orbital period (years), colour
    private static final Object[][] PLANETS = {
            {"Mercury", 0.387, 2440, 0.241, 0xFFA9A9A9},
            {"Venus", 0.723, 6052, 0.615, 0xFFE8CDA0},
            {"Terra", 1.000, 6371, 1.000, 0xFF4F8FD8},                // Earth
            {"Mars", 1.524, 3390, 1.881, 0xFFD0603A},
            {"Jupiter", 5.203, 69911, 11.86, 0xFFD8B48A},
            {"Saturn", 9.537, 58232, 29.46, 0xFFE3C88A},
            {"Uranus", 19.19, 25362, 84.01, 0xFF9FE3E8},
            {"Neptune", 30.07, 24622, 164.8, 0xFF4F72E0},
            {"Pluto", 39.48, 1188, 248.0, 0xFFC8B8A8},
    };
    // planet index, radius (km), distance from planet (thousand km), period (days; negative = retrograde)
    private static final double[][] MOONS = {
            {2, 1737, 384.4, 27.32},                                   // Moon
            {3, 11.3, 9.376, 0.319}, {3, 6.2, 23.46, 1.263},           // Phobos, Deimos
            {4, 1822, 421.7, 1.769}, {4, 1561, 671.0, 3.551},          // Io, Europa
            {4, 2634, 1070.4, 7.155}, {4, 2410, 1882.7, 16.69},        // Ganymede, Callisto
            {5, 2575, 1221.9, 15.95}, {5, 764, 527.1, 4.518},          // Titan, Rhea
            {5, 735, 3560.8, 79.32}, {5, 561, 377.4, 2.737},           // Iapetus, Dione
            {5, 531, 294.6, 1.888},                                    // Tethys
            {6, 789, 435.9, 8.706}, {6, 761, 583.5, 13.46},            // Titania, Oberon
            {6, 585, 266.0, 4.144}, {6, 579, 191.0, 2.520},            // Umbriel, Ariel
            {6, 236, 129.4, 1.413},                                    // Miranda
            {7, 1353, 354.8, -5.877}, {7, 210, 117.6, 1.122},          // Triton (retrograde), Proteus
            {8, 606, 19.6, 6.387},                                     // Charon
    };

    private static final String[] MOON_NAMES = {"Luna", "Phobos", "Deimos", "Io", "Europa", "Ganymede", "Callisto",
            "Titan", "Rhea", "Iapetus", "Dione", "Tethys", "Titania", "Oberon", "Umbriel", "Ariel", "Miranda",
            "Triton", "Proteus", "Charon"};

    // The body shown in the reticle gets a ring hugging it and a name flag, wherever it is on screen.
    private String highlight;
    private float highlightAlpha;
    private final Paint tag = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float tagX, tagY, tagR;
    private boolean tagVisible;

    void setHighlight(String name, float alpha) { highlight = name; highlightAlpha = alpha; }

    private final float[] phase = new float[PLANETS.length];
    private final float[] moonPhase = new float[MOONS.length];
    private final RectF oval = new RectF();

    SolarSystem() {
        Random r = new Random(1977);                                   // fixed: same layout every boot
        for (int i = 0; i < phase.length; i++) phase[i] = r.nextFloat();
        for (int i = 0; i < moonPhase.length; i++) moonPhase[i] = r.nextFloat();
    }

    /** Ring radius of planet i, given Mercury's ring and the radius Pluto's ring should have. */
    private static float ringR(int i, float rMercury, float rPluto) {
        return radiusAt((double) PLANETS[i][1], rMercury, rPluto);
    }

    /** Screen radius for a distance from the sun in AU, on the same compressed scale as the rings. */
    private static float radiusAt(double au, float rMercury, float rPluto) {
        double a0 = (double) PLANETS[0][1], aP = (double) PLANETS[PLANETS.length - 1][1];
        double k = Math.log(rPluto / rMercury) / Math.log(aP / a0);
        return (float) (rMercury * Math.pow(au / a0, k));
    }

    // ---------------------------------------------------------------- belts
    //
    // Main asteroid belt between Mars and Jupiter, 2.1-3.3 AU, densest around 2.7 AU, with the
    // Kirkwood gaps (lanes cleared by Jupiter's resonances at 2.50, 2.82 and 2.95 AU), plus Ceres,
    // Vesta, Pallas and Hygiea on their real orbits. Kuiper belt past Neptune: plutinos at 39.4 AU
    // (locked to Neptune like Pluto), the "classical" belt around 42-48 AU and a thin scattered tail;
    // icy, dim and slow. Each rock has its own eccentric orbit and Kepler-style speed (compressed like
    // the planets). Only rocks currently on screen are drawn, batched by size.
    private final class Belt {
        final float[] a, e, w, theta, speed;
        final int[] bucket;
        final String[] names;                                  // named members (first entries), or null
        final int[] cols; final float[] sizes;
        final float[][] pts; final int[] ptsN;

        Belt(int n, long seed, java.util.function.Function<Random, float[]> orbit, float[][] named, String[] names,
             int[] cols, float[] sizes, float speed0, float a0, float[] bucketOdds) {
            Random r = new Random(seed);
            a = new float[n]; e = new float[n]; w = new float[n]; theta = new float[n]; speed = new float[n]; bucket = new int[n];
            this.names = names; this.cols = cols; this.sizes = sizes;
            for (int i = 0; i < n; i++) {
                float[] ae = orbit.apply(r);
                a[i] = ae[0]; e[i] = ae[1];
                w[i] = (float) (r.nextFloat() * Math.PI * 2);
                theta[i] = (float) (r.nextFloat() * Math.PI * 2);
                float s = r.nextFloat();
                int b = 0;
                while (b < bucketOdds.length && s >= bucketOdds[b]) b++;
                bucket[i] = b;
            }
            for (int i = 0; named != null && i < named.length; i++) {
                a[i] = named[i][0]; e[i] = named[i][1]; bucket[i] = cols.length - 1;
            }
            for (int i = 0; i < n; i++) speed[i] = (float) (speed0 * Math.pow(a0 / a[i], 0.525));   // rad/s
            pts = new float[cols.length][n * 2];
            ptsN = new int[cols.length];
        }

        void draw(Canvas c, Paint p, float cx, float cy, float rMercury, float rPluto, int wd, int h, float dp, float t) {
            for (int b = 0; b < cols.length; b++) ptsN[b] = 0;
            for (int i = 0; i < a.length; i++) {
                double th = theta[i] + speed[i] * t;
                double cos = Math.cos(th);
                if (cos <= 0) continue;                        // far side of the sun: off screen
                // true distance on an ellipse, mapped to screen with the rings' compressed scale
                double au = a[i] * (1 - e[i] * e[i]) / (1 + e[i] * Math.cos(th - w[i]));
                float R = radiusAt(au, rMercury, rPluto);
                float x = (float) (cx + cos * R), y = (float) (cy + Math.sin(th) * R);
                if (x < -4 || x > wd + 4 || y < -4 || y > h + 4) continue;
                int b = bucket[i];
                pts[b][ptsN[b]++] = x;
                pts[b][ptsN[b]++] = y;
                if (names != null && i < names.length && names[i].equals(highlight)) mark(x, y, sizes[b] * dp * 0.5f);
            }
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int b = 0; b < cols.length; b++) {
                if (ptsN[b] == 0) continue;
                p.setColor(cols[b]);
                p.setStrokeWidth(sizes[b] * dp);
                c.drawPoints(pts[b], 0, ptsN[b], p);
            }
        }
    }

    private Belt asteroids, kuiper;

    private void buildBelts() {
        float[] gaps = {2.50f, 2.82f, 2.95f};
        asteroids = new Belt(1600, 4, r -> {
            float a;
            outer:
            while (true) {
                a = (float) (2.7 + r.nextGaussian() * 0.28);
                if (a < 2.1f || a > 3.3f) continue;
                for (float g : gaps) if (Math.abs(a - g) < 0.022f) continue outer;
                break;
            }
            return new float[]{a, r.nextFloat() * 0.12f};
        }, new float[][]{{2.77f, 0.08f}, {2.36f, 0.09f}, {2.77f, 0.23f}, {3.14f, 0.11f}},
                new String[]{"Ceres", "Vesta", "Pallas", "Hygiea"},
                new int[]{0x8C8C8478, 0xB09A9184, 0xD0B3A694, 0xF0CDBFAA}, new float[]{1.0f, 1.5f, 2.2f, 3.0f},
                0.018f, 2.7f, new float[]{0.70f, 0.92f, 0.99f});
        kuiper = new Belt(1100, 33, r -> {
            float k = r.nextFloat();
            if (k < 0.25f) return new float[]{39.4f + (float) r.nextGaussian() * 0.3f, 0.05f + r.nextFloat() * 0.25f};   // plutinos
            if (k < 0.85f) {                                                                                              // classical belt
                float a = 44f + (float) r.nextGaussian() * 1.6f;
                return new float[]{Math.max(42f, Math.min(48f, a)), r.nextFloat() * 0.08f};
            }
            return new float[]{48f + r.nextFloat() * 12f, 0.1f + r.nextFloat() * 0.35f};                               // scattered tail
        }, null, null,
                new int[]{0x5A8FA4B8, 0x80A8BCCC, 0xA8C4D4E0}, new float[]{0.9f, 1.3f, 1.9f},
                0.006f, 44f, new float[]{0.78f, 0.97f});
    }

    void drawBelt(Canvas c, Paint p, float cx, float cy, float rMercury, float rPluto, int w, int h, float dp, float t) {
        if (asteroids == null) buildBelts();
        asteroids.draw(c, p, cx, cy, rMercury, rPluto, w, h, dp, t);
        kuiper.draw(c, p, cx, cy, rMercury, rPluto, w, h, dp, t);
    }

    /** Screen radii of all nine planet rings (for keeping background stars off the lines). */
    static float[] ringRadii(float rMercury, float rPluto) {
        float[] out = new float[PLANETS.length];
        for (int i = 0; i < out.length; i++) out[i] = ringR(i, rMercury, rPluto);
        return out;
    }

    /** All nine rings, the same faint tone (Mercury's is the menu ring). */
    void drawRings(Canvas c, Paint p, float cx, float cy, float rMercury, float rPluto, float dp, float alpha) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * dp);
        for (int i = 0; i < PLANETS.length; i++) {
            p.setColor(Color.argb((int) (0x38 * alpha), 200, 230, 245));             // all rings the same tone, the menu ring included
            c.drawCircle(cx, cy, ringR(i, rMercury, rPluto), p);
        }
    }

    private void mark(float x, float y, float r) { tagX = x; tagY = y; tagR = r; tagVisible = true; }

    /** Ring hugging the highlighted body, plus a leader line to a flag with its name. */
    private void drawTag(Canvas c, int h, float dp) {
        tagVisible = false;
        if (highlightAlpha <= 0f || highlight == null) return;
        int a = (int) (255 * highlightAlpha);
        int w = c.getWidth();
        if (tagX < -tagR || tagX > w + tagR || tagY < -tagR || tagY > h + tagR) return;   // off screen
        float rr = tagR + 5 * dp;
        tag.setStyle(Paint.Style.STROKE);
        tag.setStrokeWidth(1.5f * dp);
        tag.setColor(Color.argb(a, 63, 247, 255));
        c.drawCircle(tagX, tagY, rr, tag);
        // flag goes up and to the right, or to the left near the right edge / top
        boolean left = tagX > w * 0.80f;
        boolean down = tagY < h * 0.12f;
        float sx = (float) (tagX + (left ? -1 : 1) * rr * 0.7071f), sy = (float) (tagY + (down ? 1 : -1) * rr * 0.7071f);
        float ex = sx + (left ? -1 : 1) * 16 * dp, ey = sy + (down ? 1 : -1) * 16 * dp;
        c.drawLine(sx, sy, ex, ey, tag);
        String label = highlight.toUpperCase(java.util.Locale.US);
        tag.setStyle(Paint.Style.FILL);
        tag.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD));
        tag.setTextSize(h * 0.019f);
        tag.setLetterSpacing(0.12f);
        float tw = tag.measureText(label), pad = 6 * dp, bh = h * 0.019f + pad * 1.4f;
        float bx0 = left ? ex - tw - pad * 2 : ex, by0 = down ? ey : ey - bh;
        tag.setColor(Color.argb((int) (a * 0.75f), 4, 14, 22));
        c.drawRect(bx0, by0, bx0 + tw + pad * 2, by0 + bh, tag);
        tag.setStyle(Paint.Style.STROKE);
        tag.setStrokeWidth(1.2f * dp);
        tag.setColor(Color.argb(a, 63, 247, 255));
        c.drawRect(bx0, by0, bx0 + tw + pad * 2, by0 + bh, tag);
        tag.setStyle(Paint.Style.FILL);
        tag.setColor(Color.argb(a, 230, 250, 255));
        c.drawText(label, bx0 + pad, by0 + bh - pad * 0.95f, tag);
    }

    void drawPlanets(Canvas c, Paint p, float cx, float cy, float rMercury, float rPluto, int h, float dp, float t) {
        float unit = h * 0.04f / 69911f;                              // px per km of radius
        float minR = 1f * dp;                                       // smallest visible dot (Pluto, Mercury, most moons)
        float moonScale = h * 0.055f;                                 // px per sqrt(million km)
        for (int i = 0; i < PLANETS.length; i++) {
            float R = ringR(i, rMercury, rPluto);
            // sweep the on-screen arc, top to bottom
            double half = Math.asin(Math.min(1.0, (h * 0.5 + 40 * dp) / R));
            double years = (double) PLANETS[i][3];
            double pass = 40.0 * Math.pow(years / 0.241, 0.35);        // seconds per pass: Mercury 40 s, Pluto ~7.5 min
            double f = (t / pass + phase[i]) % 1.0;
            double a = -half + f * 2 * half;
            float x = (float) (cx + Math.cos(a) * R), y = (float) (cy + Math.sin(a) * R);
            float pr = Math.max(minR, (int) PLANETS[i][2] * unit);
            int col = (int) PLANETS[i][4];

            // (bx, by) is the point the moons circle. For Pluto and Charon - a tidally locked double - it is
            // their barycentre, which lies between them: Pluto swings around it on a small circle, Charon on
            // a big one opposite (Charon is 12.2% of Pluto's mass, so the split is 10.9% / 89.1%).
            float bx = x, by = y;
            // moons first so the planet sits on top of the ones passing behind it
            for (int m = 0; m < MOONS.length; m++) {
                if ((int) MOONS[m][0] != i) continue;
                double dist = pr + moonScale * Math.sqrt(MOONS[m][2] / 1000.0);
                double days = MOONS[m][3];
                double per = 6.0 * Math.pow(Math.abs(days), 0.4);    // seconds per moon orbit
                double ang = Math.signum(days) * (t / per + moonPhase[m]) * 2 * Math.PI;
                if (i == 8) {
                    double share = 0.122 / 1.122;
                    x = (float) (bx - Math.cos(ang) * dist * share);
                    y = (float) (by - Math.sin(ang) * dist * share * 0.92);
                    dist *= 1 - share;
                }
                float mx = (float) (bx + Math.cos(ang) * dist), my = (float) (by + Math.sin(ang) * dist * 0.92);
                float mr = Math.max(minR, (float) MOONS[m][1] * unit);
                p.setShader(null);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFD6DCE0);
                c.drawCircle(mx, my, mr, p);
                if (MOON_NAMES[m].equals(highlight)) mark(mx, my, mr);
            }

            if (i == 5) drawSaturnRings(c, p, x, y, pr, dp, false);   // back half, behind the planet
            // lit from the sun (to the left): bright spot offset toward it, dark limb away from it
            float lx = (float) (x - Math.cos(a) * pr * 0.45f), ly = (float) (y - Math.sin(a) * pr * 0.45f);
            p.setStyle(Paint.Style.FILL);
            if (pr > 2.5f * dp) {
                p.setShader(new RadialGradient(lx, ly, pr * 1.6f,
                        new int[]{lighten(col), col, darken(col)}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            } else {
                p.setShader(null);
                p.setColor(col);
            }
            c.drawCircle(x, y, pr, p);
            p.setShader(null);
            if (i == 4) {                                             // Jupiter's cloud bands
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1f, pr * 0.09f));
                p.setColor(0x55915E3A);
                for (float b : new float[]{-0.45f, -0.15f, 0.2f, 0.5f}) {
                    float hw = (float) Math.sqrt(Math.max(0, 1 - b * b)) * pr * 0.96f;
                    c.drawLine(x - hw, y + b * pr, x + hw, y + b * pr, p);
                }
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x88B5523A);                                // Great Red Spot
                oval.set(x + pr * 0.15f, y + pr * 0.22f, x + pr * 0.45f, y + pr * 0.38f);
                c.drawOval(oval, p);
            }
            if (i == 5) drawSaturnRings(c, p, x, y, pr, dp, true);    // front half, over the planet
            if (PLANETS[i][0].equals(highlight)) mark(x, y, i == 5 ? pr * 2.3f : pr);
        }
        if (tagVisible) drawTag(c, h, dp);
    }

    /** Saturn's rings as a tilted ellipse (real proportions: 1.24-2.27 planet radii). */
    private void drawSaturnRings(Canvas c, Paint p, float x, float y, float pr, float dp, boolean front) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        for (int k = 0; k < 3; k++) {
            float rr = pr * (1.45f + k * 0.3f);
            p.setStrokeWidth(Math.max(1f, pr * 0.16f));
            p.setColor(k == 1 ? 0xAAE8D4A6 : 0x77CDB58A);
            oval.set(x - rr, y - rr * 0.32f, x + rr, y + rr * 0.32f);
            c.save();
            c.rotate(-18, x, y);
            c.drawArc(oval, front ? 0 : 180, 180, false, p);
            c.restore();
        }
    }

    private static int lighten(int c) {
        return Color.rgb(Math.min(255, Color.red(c) + 60), Math.min(255, Color.green(c) + 60), Math.min(255, Color.blue(c) + 60));
    }

    private static int darken(int c) {
        return Color.rgb(Color.red(c) / 5, Color.green(c) / 5, Color.blue(c) / 5);
    }
}
