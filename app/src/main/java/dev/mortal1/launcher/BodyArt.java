package dev.mortal1.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * Procedural portraits of the planets and moons for the reticle: each drawn from its real look
 * (Jupiter's bands and Great Red Spot, Saturn's rings, Earth's oceans and clouds, Mars's dark plains
 * and polar cap, Io's volcanoes, Europa's cracks, Pluto's heart...), lit from the left like the
 * planets on the orbits. Nothing is loaded from files.
 */
final class BodyArt {
    /** The reticle's cycle: each planet followed by its moons. */
    static final String[] ORDER = {
            "Mercury", "Venus", "Earth", "Moon", "Mars", "Phobos", "Deimos",
            "Jupiter", "Io", "Europa", "Ganymede", "Callisto",
            "Saturn", "Titan", "Rhea", "Iapetus", "Dione", "Tethys",
            "Uranus", "Titania", "Oberon", "Umbriel", "Ariel", "Miranda",
            "Neptune", "Triton", "Proteus", "Pluto", "Charon",
    };

    private BodyArt() {}

    /** Square ARGB bitmap of the body filling a circle of the given diameter. */
    static Bitmap render(String name, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float cx = size / 2f, cy = size / 2f, R = size / 2f;
        Random r = new Random(name.hashCode());
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path clip = new Path();
        RectF o = new RectF();

        boolean saturn = name.equals("Saturn");
        if (saturn) R *= 0.52f;                                   // leave room for the rings
        boolean lumpy = name.equals("Phobos") || name.equals("Deimos") || name.equals("Proteus");

        // body outline (lumpy for the small irregular moons)
        clip.reset();
        if (lumpy) {
            int n = 36;
            for (int i = 0; i <= n; i++) {
                double a = i * Math.PI * 2 / n;
                float rr = R * (0.84f + 0.10f * (float) Math.sin(a * 2 + r.nextFloat() * 0.4f)
                        + 0.05f * (float) Math.sin(a * 5 + 1.3f) + r.nextFloat() * 0.02f);
                float x = (float) (cx + Math.cos(a) * rr * (name.equals("Phobos") ? 1.08f : 1f));
                float y = (float) (cy + Math.sin(a) * rr * (name.equals("Phobos") ? 0.86f : 0.95f));
                if (i == 0) clip.moveTo(x, y); else clip.lineTo(x, y);
            }
            clip.close();
        } else {
            clip.addCircle(cx, cy, R, Path.Direction.CW);
        }

        if (saturn) drawSaturnRings(c, p, cx, cy, R, o, false);
        c.save();
        c.clipPath(clip);

        switch (name) {
            case "Jupiter": {
                base(c, p, cx, cy, R, 0xFFD9C3A0);
                int[] bands = {0xFFB98A5C, 0xFFE8D9BE, 0xFFA8714A, 0xFFEADDC4, 0xFFC0905F, 0xFFE2CFAE, 0xFF9C6A44, 0xFFDCC7A4};
                bandsH(c, p, cx, cy, R, bands, r, 0.9f);
                swirls(c, p, cx, cy, R, r, 160, 0x30FFFFFF, 0x30804020);
                p.setColor(0xFFC0563A);                                 // Great Red Spot
                o.set(cx + R * 0.05f, cy + R * 0.28f, cx + R * 0.48f, cy + R * 0.48f);
                c.drawOval(o, p);
                p.setColor(0x66F0D8C0);
                o.inset(R * 0.07f, R * 0.04f);
                c.drawOval(o, p);
                break;
            }
            case "Saturn":
                base(c, p, cx, cy, R, 0xFFE3CD95);
                bandsH(c, p, cx, cy, R, new int[]{0xFFD9BE80, 0xFFEBDAA9, 0xFFCFAF6E, 0xFFE8D5A0, 0xFFC9A766, 0xFFE0C78E}, r, 0.5f);
                break;
            case "Uranus":
                base(c, p, cx, cy, R, 0xFFA6E3E8);
                bandsH(c, p, cx, cy, R, new int[]{0xFF9EDDE3, 0xFFB0E8EC, 0xFF98D8DF}, r, 0.15f);
                break;
            case "Neptune":
                base(c, p, cx, cy, R, 0xFF3F64D8);
                bandsH(c, p, cx, cy, R, new int[]{0xFF3A5CCB, 0xFF4A70E0, 0xFF3456C2, 0xFF4468DA}, r, 0.3f);
                p.setColor(0xFF1E2F80);                                 // Great Dark Spot
                o.set(cx - R * 0.35f, cy - R * 0.25f, cx - R * 0.02f, cy - R * 0.05f);
                c.drawOval(o, p);
                swirls(c, p, cx, cy, R, r, 12, 0xAAFFFFFF, 0x55FFFFFF);
                break;
            case "Venus":
                base(c, p, cx, cy, R, 0xFFE9D3A3);
                swirls(c, p, cx, cy, R, r, 140, 0x40FFF6DC, 0x40B08850);
                break;
            case "Earth":
                base(c, p, cx, cy, R, 0xFF1F5FB4);
                blobs(c, p, cx, cy, R, r, 7, 26, new int[]{0xFF3C7A3A, 0xFF6E8A42, 0xFFB09460, 0xFF2F6B35}, 0.10f, 0.22f);
                p.setColor(0xF0F4F8FF);                                 // polar caps
                c.drawCircle(cx, cy - R * 1.02f, R * 0.30f, p);
                c.drawCircle(cx, cy + R * 1.04f, R * 0.26f, p);
                swirls(c, p, cx, cy, R, r, 120, 0xA0FFFFFF, 0x70FFFFFF);
                break;
            case "Mars":
                base(c, p, cx, cy, R, 0xFFC1633A);
                blobs(c, p, cx, cy, R, r, 6, 22, new int[]{0xFF8A3E24, 0xFF9A4A2C, 0xFFD58050}, 0.08f, 0.2f);
                p.setColor(0xF0F6F0EA);
                c.drawCircle(cx, cy - R * 1.0f, R * 0.26f, p);
                break;
            case "Mercury":
                base(c, p, cx, cy, R, 0xFF9C9690);
                craters(c, p, cx, cy, R, r, 90, 0xFF6F6A66, 0xFFC4BFB8);
                break;
            case "Moon":
                base(c, p, cx, cy, R, 0xFFBDBAB4);
                blobs(c, p, cx, cy, R, r, 5, 14, new int[]{0xFF7E7B78, 0xFF8C8986}, 0.10f, 0.24f);   // maria
                craters(c, p, cx, cy, R, r, 70, 0xFF8E8A86, 0xFFE2DFDA);
                break;
            case "Io":
                base(c, p, cx, cy, R, 0xFFE8D45A);
                blobs(c, p, cx, cy, R, r, 6, 10, new int[]{0xFFD98E3A, 0xFFF2E9A0, 0xFFC9A040}, 0.08f, 0.2f);
                for (int i = 0; i < 40; i++) {                           // volcanic hot spots
                    p.setColor(r.nextBoolean() ? 0xFF3A2210 : 0xFFB8401E);
                    c.drawCircle(cx + (r.nextFloat() * 2 - 1) * R, cy + (r.nextFloat() * 2 - 1) * R, R * (0.015f + r.nextFloat() * 0.035f), p);
                }
                break;
            case "Europa":
                base(c, p, cx, cy, R, 0xFFE9E1D2);
                cracks(c, p, cx, cy, R, r, 45, 0xB0A0603A);
                break;
            case "Ganymede":
                base(c, p, cx, cy, R, 0xFF9C9284);
                blobs(c, p, cx, cy, R, r, 6, 16, new int[]{0xFF6E6458, 0xFFC4BBAC}, 0.1f, 0.24f);
                craters(c, p, cx, cy, R, r, 40, 0xFF5E5850, 0xFFE0D8CC);
                break;
            case "Callisto":
                base(c, p, cx, cy, R, 0xFF5E564C);
                craters(c, p, cx, cy, R, r, 160, 0xFF3E3832, 0xFFCFC7BC);
                break;
            case "Titan":
                base(c, p, cx, cy, R, 0xFFD9A043);
                bandsH(c, p, cx, cy, R, new int[]{0xFFD39A40, 0xFFE0AA50, 0xFFC98E38}, r, 0.2f);
                break;
            case "Iapetus":                                              // two-tone: dark leading side
                base(c, p, cx, cy, R, 0xFFD8D2C6);
                p.setColor(0xFF3C2E22);
                c.drawCircle(cx - R * 0.55f, cy, R * 0.95f, p);
                craters(c, p, cx, cy, R, r, 50, 0xFF8E8678, 0xFFF0EAE0);
                break;
            case "Triton":
                base(c, p, cx, cy, R, 0xFFD8C8BE);
                blobs(c, p, cx, cy, R, r, 5, 18, new int[]{0xFFE8B8A8, 0xFFB09A90, 0xFFF0E4DC}, 0.08f, 0.2f);
                break;
            case "Pluto":
                base(c, p, cx, cy, R, 0xFFC7A88C);
                blobs(c, p, cx, cy, R, r, 5, 14, new int[]{0xFF6E4A34, 0xFF8A6448}, 0.1f, 0.26f);
                p.setColor(0xFFF2E8DC);                                 // the "heart" (Tombaugh Regio)
                heart(c, p, cx + R * 0.12f, cy + R * 0.18f, R * 0.42f);
                break;
            case "Charon":
                base(c, p, cx, cy, R, 0xFFA8A29C);
                p.setColor(0xFF6A4A3A);                                 // dark red north pole
                c.drawCircle(cx, cy - R * 0.95f, R * 0.45f, p);
                craters(c, p, cx, cy, R, r, 40, 0xFF7E7872, 0xFFD0CAC4);
                break;
            case "Phobos": case "Deimos": case "Proteus":
                base(c, p, cx, cy, R, name.equals("Proteus") ? 0xFF6C6864 : 0xFF7A6E64);
                craters(c, p, cx, cy, R, r, name.equals("Deimos") ? 25 : 60, 0xFF4E4640, 0xFFA89C90);
                break;
            default:                                                     // icy moons: Rhea, Dione, Tethys, Uranus's moons
                int tint = name.equals("Umbriel") ? 0xFF6E6A66 : name.equals("Ariel") ? 0xFFCFCBC6
                        : name.equals("Miranda") ? 0xFFB8B4AE : name.equals("Oberon") ? 0xFF948A84
                        : name.equals("Titania") ? 0xFFAAA19A : 0xFFD6D3CE;
                base(c, p, cx, cy, R, tint);
                craters(c, p, cx, cy, R, r, 80, darker(tint), 0xFFF4F2EE);
                if (name.equals("Miranda")) cracks(c, p, cx, cy, R, r, 14, 0x90504A44);
        }

        // lighting: bright limb toward the sun (left), night side to the right
        p.setShader(new RadialGradient(cx - R * 0.45f, cy - R * 0.2f, R * 1.7f,
                new int[]{0x22FFFFFF, 0x00000000, 0xC0000000}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, size, size, p);
        p.setShader(null);
        c.restore();
        if (saturn) drawSaturnRings(c, p, cx, cy, R, o, true);
        return b;
    }

    // ------------------------------------------------------------------ painting helpers

    private static void base(Canvas c, Paint p, float cx, float cy, float R, int col) {
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawCircle(cx, cy, R * 1.2f, p);
    }

    /** Horizontal bands of varying width with slightly wavy edges. */
    private static void bandsH(Canvas c, Paint p, float cx, float cy, float R, int[] cols, Random r, float contrast) {
        float y = cy - R;
        int i = 0;
        while (y < cy + R) {
            float hgt = R * (0.06f + r.nextFloat() * 0.16f);
            int col = cols[i++ % cols.length];
            p.setColor(Color.argb((int) (255 * contrast), Color.red(col), Color.green(col), Color.blue(col)));
            c.drawRect(cx - R, y, cx + R, y + hgt, p);
            y += hgt;
        }
    }

    /** Thin curved cloud streaks. */
    private static void swirls(Canvas c, Paint p, float cx, float cy, float R, Random r, int n, int light, int dark) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        RectF o = new RectF();
        for (int i = 0; i < n; i++) {
            p.setColor(r.nextBoolean() ? light : dark);
            p.setStrokeWidth(R * (0.008f + r.nextFloat() * 0.03f));
            float x = cx + (r.nextFloat() * 2 - 1) * R, y = cy + (r.nextFloat() * 2 - 1) * R;
            float len = R * (0.08f + r.nextFloat() * 0.35f);
            o.set(x - len, y - len * 0.22f, x + len, y + len * 0.22f);
            c.drawArc(o, r.nextFloat() * 360, 40 + r.nextFloat() * 110, false, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** Irregular patches (continents, maria, plains): clusters of overlapping circles. */
    private static void blobs(Canvas c, Paint p, float cx, float cy, float R, Random r, int clusters, int per,
                              int[] cols, float minS, float maxS) {
        p.setStyle(Paint.Style.FILL);
        for (int k = 0; k < clusters; k++) {
            float ax = cx + (r.nextFloat() * 1.7f - 0.85f) * R, ay = cy + (r.nextFloat() * 1.5f - 0.75f) * R;
            int col = cols[r.nextInt(cols.length)];
            p.setColor(col);
            for (int i = 0; i < per; i++) {
                float s = R * (minS + r.nextFloat() * (maxS - minS));
                c.drawCircle(ax + (r.nextFloat() - 0.5f) * R * 0.6f, ay + (r.nextFloat() - 0.5f) * R * 0.45f, s * 0.6f, p);
            }
        }
    }

    /** Craters: dark floor with a bright rim on the sunward side. */
    private static void craters(Canvas c, Paint p, float cx, float cy, float R, Random r, int n, int dark, int rim) {
        for (int i = 0; i < n; i++) {
            float x = cx + (r.nextFloat() * 2 - 1) * R, y = cy + (r.nextFloat() * 2 - 1) * R;
            float s = R * (float) (0.012 + Math.pow(r.nextFloat(), 3) * 0.12);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(150, Color.red(dark), Color.green(dark), Color.blue(dark)));
            c.drawCircle(x, y, s, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, s * 0.22f));
            p.setColor(Color.argb(130, Color.red(rim), Color.green(rim), Color.blue(rim)));
            c.drawArc(new RectF(x - s, y - s, x + s, y + s), 110, 160, false, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** Long thin fractures (Europa's lineae). */
    private static void cracks(Canvas c, Paint p, float cx, float cy, float R, Random r, int n, int col) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        Path path = new Path();
        for (int i = 0; i < n; i++) {
            p.setStrokeWidth(R * (0.004f + r.nextFloat() * 0.012f));
            float x = cx + (r.nextFloat() * 2 - 1) * R, y = cy + (r.nextFloat() * 2 - 1) * R;
            double a = r.nextDouble() * Math.PI;
            path.reset();
            path.moveTo(x, y);
            for (int s = 0; s < 6; s++) {
                a += (r.nextDouble() - 0.5) * 0.5;
                x += Math.cos(a) * R * 0.15f; y += Math.sin(a) * R * 0.15f;
                path.lineTo(x, y);
            }
            c.drawPath(path, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private static void heart(Canvas c, Paint p, float x, float y, float s) {
        Path h = new Path();
        h.moveTo(x, y + s * 0.55f);
        h.cubicTo(x - s * 1.1f, y - s * 0.1f, x - s * 0.55f, y - s * 0.85f, x, y - s * 0.35f);
        h.cubicTo(x + s * 0.55f, y - s * 0.85f, x + s * 1.1f, y - s * 0.1f, x, y + s * 0.55f);
        h.close();
        c.drawPath(h, p);
    }

    /** Saturn's ring system (C, B, Cassini division, A), tilted; back or front half. */
    private static void drawSaturnRings(Canvas c, Paint p, float cx, float cy, float R, RectF o, boolean front) {
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        float[][] rings = {{1.28f, 0.12f}, {1.50f, 0.30f}, {1.83f, 0.20f}};
        int[] cols = {0x557A6A52, 0xC0D8C49A, 0xA0C8B288};
        c.save();
        c.rotate(-16, cx, cy);
        for (int k = 0; k < rings.length; k++) {
            float[] rg = rings[k];
            float rr = R * rg[0];
            p.setStrokeWidth(R * rg[1]);
            p.setColor(cols[k]);
            o.set(cx - rr, cy - rr * 0.28f, cx + rr, cy + rr * 0.28f);
            c.drawArc(o, front ? 0 : 180, 180, false, p);
        }
        c.restore();
        p.setStyle(Paint.Style.FILL);
    }

    private static int darker(int c) {
        return Color.rgb(Color.red(c) * 6 / 10, Color.green(c) * 6 / 10, Color.blue(c) * 6 / 10);
    }
}
