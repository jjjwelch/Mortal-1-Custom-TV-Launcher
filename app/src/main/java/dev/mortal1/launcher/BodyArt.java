package dev.mortal1.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import java.util.Random;

/**
 * Portraits of the planets, moons, asteroids and dwarf planets for the reticle, rendered pixel by
 * pixel as lit globes: every pixel gets a surface normal (real day/night shading), a texture looked
 * up on the sphere with seamless 3D noise (continents, clouds, turbulent bands, grainy rock),
 * shaded craters with raised rims and ejecta, and an atmosphere glow at the limb where there is one.
 * Features follow each body's real look. Nothing is loaded from files. Runs on a background thread.
 */
final class BodyArt {
    /** The reticle's cycle: planets in order, each followed by its moons; the big asteroids after Mars. */
    static final String[] ORDER = {
            "Mercury", "Venus", "Terra", "Luna", "Mars", "Phobos", "Deimos",
            "Ceres", "Vesta", "Pallas", "Hygiea",
            "Jupiter", "Io", "Europa", "Ganymede", "Callisto",
            "Saturn", "Titan", "Rhea", "Iapetus", "Dione", "Tethys",
            "Uranus", "Titania", "Oberon", "Umbriel", "Ariel", "Miranda",
            "Neptune", "Triton", "Proteus", "Pluto", "Charon", "Eris",
    };

    private BodyArt() {}

    // light from the upper left, toward the viewer (x right, y up, z toward viewer)
    private static final double LX, LY, LZ;
    static {
        double x = -0.58, y = 0.32, z = 0.75, n = Math.sqrt(x * x + y * y + z * z);
        LX = x / n; LY = y / n; LZ = z / n;
    }

    static Bitmap render(String name, int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        boolean saturn = name.equals("Saturn");
        double R = size / 2.0 * (saturn ? 0.44 : 1.0), cx = size / 2.0, cy = size / 2.0;
        Body b = new Body(name);
        int[] px = new int[size * size];
        double[] col = new double[3];

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double sx = (x + 0.5 - cx) / R, sy = -(y + 0.5 - cy) / R;
                double edge = b.outline(Math.atan2(sy, sx));            // 1 for spheres, lumpy for small bodies
                double rr = Math.sqrt(sx * sx + sy * sy) / edge;
                if (rr > 1.0) continue;
                double nx = sx / edge, ny = sy / edge, nz = Math.sqrt(Math.max(0, 1 - rr * rr));
                b.surface(nx, ny, nz, col);
                double d = nx * LX + ny * LY + nz * LZ;
                double lit = 0.05 + 0.95 * smooth(-0.08, 0.35, d) * (0.55 + 0.45 * Math.max(0, d));
                double r = col[0] * lit, g = col[1] * lit, bl = col[2] * lit;
                if (b.atmo != null) {
                    double limb = Math.pow(1 - nz, 2.2) * smooth(-0.25, 0.4, d) * b.atmoStrength;
                    r += (b.atmo[0] - r) * limb; g += (b.atmo[1] - g) * limb; bl += (b.atmo[2] - bl) * limb;
                }
                double a = Math.min(1.0, (1.0 - rr) * R * edge * 0.9);   // antialiased edge
                px[y * size + x] = ((int) (255 * a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(bl);
            }
        }
        bmp.setPixels(px, 0, size, 0, 0, size, size);
        if (saturn) saturnRings(bmp, (float) cx, (float) cy, (float) R);
        return bmp;
    }

    // ------------------------------------------------------------------ bodies

    private static final class Body {
        final String name;
        final long seed;
        double[] atmo;
        double atmoStrength;
        double[] cX = new double[0], cY = cX, cZ = cX, cR = cX, cD = cX;      // craters
        double l2, l3, l5, p2, p3, p5;                                        // lumpy outline

        Body(String name) {
            this.name = name;
            // Terra/Luna keep the seeds they had as Earth/Moon (same continents and maria)
            seed = (name.equals("Terra") ? "Earth" : name.equals("Luna") ? "Moon" : name).hashCode();
            Random rnd = new Random(seed);
            switch (name) {
                case "Terra": atmo = rgb(0x7FB4FF); atmoStrength = 0.75; break;
                case "Venus": atmo = rgb(0xFFF3D6); atmoStrength = 0.5; break;
                case "Mars": atmo = rgb(0xF0B090); atmoStrength = 0.25; break;
                case "Titan": atmo = rgb(0xF2C060); atmoStrength = 0.9; break;
                case "Jupiter": case "Saturn": atmo = rgb(0xFFF0D8); atmoStrength = 0.25; break;
                case "Uranus": atmo = rgb(0xD8FAFF); atmoStrength = 0.5; break;
                case "Neptune": atmo = rgb(0x9FC0FF); atmoStrength = 0.5; break;
                case "Pluto": atmo = rgb(0xB8D0FF); atmoStrength = 0.12; break;
                default: break;
            }
            int craters = 0;
            double big = 0.18;
            switch (name) {
                case "Mercury": craters = 170; break;
                case "Luna": craters = 140; break;
                case "Callisto": craters = 220; big = 0.12; break;
                case "Ganymede": craters = 70; break;
                case "Rhea": case "Dione": case "Tethys": case "Oberon": case "Umbriel": case "Titania": craters = 140; break;
                case "Ariel": case "Miranda": craters = 70; break;
                case "Iapetus": case "Charon": craters = 90; break;
                case "Phobos": case "Deimos": case "Proteus": case "Pallas": case "Hygiea": craters = 70; big = 0.3; break;
                case "Ceres": craters = 110; break;
                case "Vesta": craters = 90; break;
                case "Europa": craters = 6; big = 0.05; break;
                default: break;
            }
            if (craters > 0) {
                cX = new double[craters]; cY = new double[craters]; cZ = new double[craters];
                cR = new double[craters]; cD = new double[craters];
                for (int i = 0; i < craters; i++) {
                    double z = rnd.nextDouble() * 2 - 1, t = rnd.nextDouble() * Math.PI * 2, s = Math.sqrt(1 - z * z);
                    cX[i] = s * Math.cos(t); cY[i] = z; cZ[i] = s * Math.sin(t);
                    cR[i] = 0.02 + Math.pow(rnd.nextDouble(), 3.2) * big;            // many small, few large
                    cD[i] = 0.5 + rnd.nextDouble() * 0.5;
                }
                if (name.equals("Vesta")) { setCrater(0, 0.15, -0.85, 0.5, 0.75, 0.6); }    // Rheasilvia basin
                if (name.equals("Phobos")) { setCrater(0, -0.3, 0.1, 0.95, 0.42, 0.9); }    // Stickney
            }
            if (name.equals("Phobos") || name.equals("Deimos") || name.equals("Proteus")
                    || name.equals("Vesta") || name.equals("Pallas")) {
                double k = name.equals("Vesta") || name.equals("Pallas") ? 0.5 : 1.0;
                l2 = (0.06 + rnd.nextDouble() * 0.06) * k; l3 = (0.03 + rnd.nextDouble() * 0.04) * k; l5 = 0.02 * k;
                p2 = rnd.nextDouble() * 6; p3 = rnd.nextDouble() * 6; p5 = rnd.nextDouble() * 6;
            }
        }

        private void setCrater(int i, double x, double y, double z, double r, double depth) {
            double n = Math.sqrt(x * x + y * y + z * z);
            cX[i] = x / n; cY[i] = y / n; cZ[i] = z / n; cR[i] = r; cD[i] = depth;
        }

        double outline(double a) {
            if (l2 == 0) return 1;
            return 0.9 + l2 * Math.cos(2 * a + p2) + l3 * Math.cos(3 * a + p3) + l5 * Math.cos(5 * a + p5);
        }

        /** Surface colour (0-1 rgb) at a point on the unit sphere. */
        void surface(double x, double y, double z, double[] o) {
            double lat = Math.asin(Math.max(-1, Math.min(1, y)));
            double lon = Math.atan2(x, z);
            double s = seed & 0xff;
            switch (name) {
                case "Jupiter": {
                    double turb = fbm(x * 3 + s, y * 3, z * 3, 5) - 0.5;
                    double band = lat + turb * 0.09 + 0.02 * Math.sin(lon * 6 + y * 20);
                    double v = Math.sin(band * 13.0) * 0.5 + 0.5, v2 = Math.sin(band * 31 + 1.2) * 0.5 + 0.5;
                    mix(o, rgb(0xEADBC0), rgb(0xB0784C), v * 0.8);
                    mixInto(o, rgb(0xC9A07A), v2 * 0.25);
                    mixInto(o, rgb(0xF4EEE4), smooth(0.55, 0.75, fbm(x * 9, y * 30, z * 9, 3)) * 0.35);
                    double gx = (lon - 0.35) / 0.32, gy = (lat + 0.38) / 0.12, gr = gx * gx + gy * gy;   // Great Red Spot
                    if (gr < 1.6) mixInto(o, rgb(0xC0583C), smooth(1.6, 0.6, gr) * 0.85);
                    if (gr < 0.35) mixInto(o, rgb(0xD88A60), smooth(0.35, 0.0, gr) * 0.4);
                    grain(o, x, y, z, 0.04);
                    return;
                }
                case "Saturn": {
                    double band = lat + (fbm(x * 3 + s, y * 3, z * 3, 4) - 0.5) * 0.03;
                    mix(o, rgb(0xEEDCAE), rgb(0xC8A468), (Math.sin(band * 16) * 0.5 + 0.5) * 0.55);
                    mixInto(o, rgb(0x8CA0A8), smooth(1.15, 1.35, lat) * 0.6);          // bluish north pole
                    grain(o, x, y, z, 0.025);
                    return;
                }
                case "Uranus": {
                    double v = Math.sin((lat + (fbm(x * 2 + s, y * 2, z * 2, 3) - 0.5) * 0.05) * 9) * 0.5 + 0.5;
                    mix(o, rgb(0xA9E4EA), rgb(0x92D3DB), v * 0.35);
                    grain(o, x, y, z, 0.015);
                    return;
                }
                case "Neptune": {
                    double turb = fbm(x * 3 + s, y * 3, z * 3, 4) - 0.5;
                    mix(o, rgb(0x4A72E2), rgb(0x2E4FBF), (Math.sin((lat + turb * 0.08) * 11) * 0.5 + 0.5) * 0.6);
                    double dx = (lon + 0.4) / 0.25, dy = (lat + 0.35) / 0.1, dr = dx * dx + dy * dy;   // Great Dark Spot
                    if (dr < 1.4) mixInto(o, rgb(0x1A2A78), smooth(1.4, 0.5, dr) * 0.8);
                    mixInto(o, rgb(0xF2F6FF), smooth(0.62, 0.78, fbm(x * 6, y * 25, z * 6, 3)) * 0.8);   // high cirrus
                    return;
                }
                case "Venus": {
                    double sw = fbm(x * 2.5 + s, y * 4 + fbm(x * 2, y * 2, z * 2, 3) * 2, z * 2.5, 5);
                    mix(o, rgb(0xF3E2B8), rgb(0xC9A66A), smooth(0.35, 0.7, sw));
                    return;
                }
                case "Terra": {                                                                // Earth
                    double land = fbm(x * 1.6 + s, y * 1.6, z * 1.6, 6);
                    double alt = smooth(0.52, 0.62, land);
                    double ice = smooth(1.05, 1.2, Math.abs(lat));
                    double dry = smooth(0.45, 0.6, fbm(x * 3, y * 3 + 7, z * 3, 4)) * smooth(0.55, 0.15, Math.abs(Math.abs(lat) - 0.4));
                    double[] ocean = mixc(rgb(0x0B3F86), rgb(0x1E6CB8), smooth(0.4, 0.52, land));
                    double[] ground = mixc(mixc(rgb(0x2F6B2F), rgb(0x5E7F3A), fbm(x * 8, y * 8, z * 8, 3)), rgb(0xC2A26A), dry);
                    mix(o, ocean, ground, alt);
                    mixInto(o, rgb(0xF4F7FA), ice);
                    double cl = smooth(0.5, 0.72, fbm(x * 3 + 11, y * 5 + fbm(x * 4, y * 4, z * 4, 3) * 1.5, z * 3, 6));
                    mixInto(o, rgb(0xFFFFFF), cl * 0.92);
                    double hx = LX, hy = LY, hz = LZ + 1, hn = Math.sqrt(hx * hx + hy * hy + hz * hz);   // sun glint
                    double spec = Math.pow(Math.max(0, (x * hx + y * hy + z * hz) / hn), 60) * (1 - alt) * (1 - cl);
                    o[0] += spec * 0.6; o[1] += spec * 0.6; o[2] += spec * 0.55;
                    return;
                }
                case "Mars": {
                    mix(o, rgb(0xC8683C), rgb(0xE0905A), smooth(0.35, 0.65, fbm(x * 6, y * 6, z * 6, 4)));
                    mixInto(o, rgb(0x6E3420), smooth(0.5, 0.62, fbm(x * 2 + s, y * 2, z * 2, 6)) * 0.75);   // dark albedo
                    mixInto(o, rgb(0xF7F2EC), smooth(1.18, 1.3, lat + (fbm(x * 8, y * 8, z * 8, 2) - 0.5) * 0.15));
                    mixInto(o, rgb(0xF0E8E0), smooth(1.25, 1.38, -lat) * 0.8);
                    grain(o, x, y, z, 0.05);
                    return;
                }
                case "Mercury": rock(o, x, y, z, rgb(0x8E8882), rgb(0xB8B2AA), 0.10); craters(o, x, y, z, 0.35); return;
                case "Luna": {                                                                 // the Moon
                    rock(o, x, y, z, rgb(0xA9A6A0), rgb(0xCFCCC6), 0.08);
                    mixInto(o, rgb(0x5E5C5A), smooth(0.52, 0.6, fbm(x * 1.4 + s, y * 1.4, z * 1.4, 5)) * 0.75);   // maria
                    craters(o, x, y, z, 0.35);
                    return;
                }
                case "Io": {
                    mix(o, rgb(0xE8D45C), rgb(0xD38A3C), smooth(0.4, 0.7, fbm(x * 3 + s, y * 3, z * 3, 5)));
                    mixInto(o, rgb(0xF4EEC0), smooth(0.6, 0.75, fbm(x * 5, y * 5 + 3, z * 5, 4)) * 0.7);
                    double v = fbm(x * 14, y * 14, z * 14, 2);                                    // volcanoes
                    mixInto(o, rgb(0xB83A1A), smooth(0.68, 0.74, v) * smooth(0.8, 0.74, v) * 0.8);
                    mixInto(o, rgb(0x2A1608), smooth(0.74, 0.8, v));
                    return;
                }
                case "Europa": {
                    mix(o, rgb(0xEFE6D6), rgb(0xC9B79C), smooth(0.45, 0.7, fbm(x * 3 + s, y * 3, z * 3, 5)));
                    double r1 = ridge(fbm(x * 4 + 5, y * 4, z * 4, 4)), r2 = ridge(fbm(x * 6, y * 6 + 9, z * 6, 4));
                    mixInto(o, rgb(0x8A4E2C), Math.max(smooth(0.93, 0.985, r1), smooth(0.95, 0.99, r2)) * 0.8);   // lineae
                    craters(o, x, y, z, 0.2);
                    return;
                }
                case "Ganymede": {
                    rock(o, x, y, z, rgb(0x6E655A), rgb(0xBDB3A4), 0.12);
                    mixInto(o, rgb(0x4E463E), smooth(0.5, 0.58, fbm(x * 2 + s, y * 2, z * 2, 5)) * 0.7);
                    mixInto(o, rgb(0xD8D0C2), smooth(0.9, 0.97, ridge(fbm(x * 9, y * 9, z * 9, 3))) * 0.4);   // grooves
                    craters(o, x, y, z, 0.3);
                    return;
                }
                case "Callisto": rock(o, x, y, z, rgb(0x433B33), rgb(0x6A6056), 0.10); craters(o, x, y, z, 0.6); return;
                case "Titan": {
                    double v = Math.sin((lat + (fbm(x * 2 + s, y * 2, z * 2, 3) - 0.5) * 0.1) * 6) * 0.5 + 0.5;
                    mix(o, rgb(0xD9A24A), rgb(0xC98A35), v * 0.4);
                    mixInto(o, rgb(0x9C6A2A), smooth(0.5, 0.65, fbm(x * 2.5, y * 2.5, z * 2.5, 4)) * 0.25);   // dunes through haze
                    return;
                }
                case "Iapetus": {
                    rock(o, x, y, z, rgb(0xCFC8BA), rgb(0xEDE7DC), 0.08);
                    double dark = smooth(-0.1, 0.35, -Math.sin(lon) + (fbm(x * 3 + s, y * 3, z * 3, 4) - 0.5) * 0.6);
                    mixInto(o, rgb(0x3A2C20), dark * 0.95);                                         // Cassini Regio
                    craters(o, x, y, z, 0.3);
                    return;
                }
                case "Triton": {
                    rock(o, x, y, z, rgb(0xC9B7AC), rgb(0xE7D9D0), 0.10);
                    mixInto(o, rgb(0xF0C4B0), smooth(-0.1, -0.5, lat) * 0.7);                       // pinkish south cap
                    mixInto(o, rgb(0x8A7A70), smooth(0.6, 0.7, fbm(x * 7 + s, y * 7, z * 7, 3)) * 0.4);   // cantaloupe terrain
                    return;
                }
                case "Pluto": {
                    rock(o, x, y, z, rgb(0xB89878), rgb(0xD8C0A4), 0.10);
                    mixInto(o, rgb(0x4E2E1E), smooth(-0.05, -0.35, lat + (fbm(x * 3 + s, y * 3, z * 3, 4) - 0.5) * 0.4) * 0.8);
                    double hx = (lon - 0.25) / 0.55, hy = (lat - 0.15 - Math.abs(hx) * 0.35) / 0.42;   // the heart (point down)
                    mixInto(o, rgb(0xF4EBDF), smooth(1.15, 0.8, hx * hx + hy * hy + (fbm(x * 6, y * 6, z * 6, 3) - 0.5) * 0.4));
                    return;
                }
                case "Charon": {
                    rock(o, x, y, z, rgb(0x9E9892), rgb(0xBDB7B0), 0.10);
                    mixInto(o, rgb(0x6A4232), smooth(0.9, 1.25, lat + (fbm(x * 4 + s, y * 4, z * 4, 3) - 0.5) * 0.3) * 0.85);   // Mordor Macula
                    craters(o, x, y, z, 0.3);
                    return;
                }
                case "Ceres": {
                    rock(o, x, y, z, rgb(0x6A6660), rgb(0x8C8882), 0.10);
                    craters(o, x, y, z, 0.35);
                    double bx = (lon - 0.2) / 0.06, by = (lat - 0.35) / 0.05;                     // Occator's bright spots
                    mixInto(o, rgb(0xF4F2EE), smooth(1.0, 0.2, bx * bx + by * by));
                    double bx2 = (lon - 0.3) / 0.03, by2 = (lat - 0.37) / 0.025;
                    mixInto(o, rgb(0xFFFFFF), smooth(1.0, 0.2, bx2 * bx2 + by2 * by2) * 0.8);
                    return;
                }
                case "Vesta": rock(o, x, y, z, rgb(0x7E7064), rgb(0xA8988A), 0.14); craters(o, x, y, z, 0.4); return;
                case "Pallas": rock(o, x, y, z, rgb(0x6E6C6A), rgb(0x92908C), 0.10); craters(o, x, y, z, 0.35); return;
                case "Hygiea": rock(o, x, y, z, rgb(0x46423E), rgb(0x5E5A55), 0.10); craters(o, x, y, z, 0.35); return;
                case "Eris": {
                    rock(o, x, y, z, rgb(0xD8D6D2), rgb(0xF4F3F0), 0.06);
                    mixInto(o, rgb(0xB8B4AE), smooth(0.6, 0.7, fbm(x * 4 + s, y * 4, z * 4, 4)) * 0.3);
                    return;
                }
                case "Phobos": case "Deimos": case "Proteus": {
                    boolean pr = name.equals("Proteus");
                    rock(o, x, y, z, pr ? rgb(0x5E5A56) : rgb(0x6A5E54), pr ? rgb(0x7E7A76) : rgb(0x8E8276), 0.14);
                    craters(o, x, y, z, 0.45);
                    if (name.equals("Phobos"))                                                      // grooves
                        mixInto(o, rgb(0x4A4038), smooth(0.92, 0.98, ridge(Math.sin(y * 22 + x * 6) * 0.5 + 0.5)) * 0.35);
                    return;
                }
                default: {                                                                       // icy moons
                    int base = name.equals("Umbriel") ? 0x5E5A56 : name.equals("Ariel") ? 0xC7C3BE
                            : name.equals("Miranda") ? 0xAEAAA4 : name.equals("Oberon") ? 0x8A807A
                            : name.equals("Titania") ? 0x9E958E : name.equals("Tethys") ? 0xDAD8D4
                            : name.equals("Dione") ? 0xCFCCC6 : 0xC6C3BD;
                    double[] b = rgb(base);
                    rock(o, x, y, z, scalec(b, 0.82), scalec(b, 1.08), 0.08);
                    if (name.equals("Dione") || name.equals("Rhea"))                               // wispy bright fractures
                        mixInto(o, rgb(0xF4F2EE), smooth(0.9, 0.97, ridge(fbm(x * 5 + s, y * 5, z * 5, 3))) * 0.6);
                    if (name.equals("Miranda"))                                                     // patchwork coronae
                        mixInto(o, rgb(0x6E6A64), smooth(0.92, 0.97, ridge(fbm(x * 3 + s, y * 3, z * 3, 3))) * 0.6);
                    craters(o, x, y, z, 0.35);
                }
            }
        }

        /** Rocky base: two tones mixed by multi-scale noise, plus fine grain. */
        void rock(double[] o, double x, double y, double z, double[] dark, double[] light, double grain) {
            double s = seed & 0xff;
            mix(o, dark, light, smooth(0.3, 0.7, fbm(x * 2.5 + s, y * 2.5, z * 2.5, 5)));
            mixInto(o, dark, smooth(0.55, 0.7, fbm(x * 7 + 3, y * 7, z * 7, 3)) * 0.3);
            grain(o, x, y, z, grain);
        }

        void grain(double[] o, double x, double y, double z, double k) {
            double n = (fbm(x * 40, y * 40, z * 40, 2) - 0.5) * 2 * k;
            o[0] += n; o[1] += n; o[2] += n;
        }

        /** Bowl darkened on the sunward wall, bright opposite wall and raised rim, faint ejecta. */
        void craters(double[] o, double x, double y, double z, double strength) {
            double shade = 0, ln = Math.sqrt(LX * LX + LY * LY);
            for (int i = 0; i < cX.length; i++) {
                double dot = x * cX[i] + y * cY[i] + z * cZ[i];
                if (dot < 0.5) continue;
                double d = Math.sqrt(Math.max(0, 2 * (1 - dot))) / cR[i];
                if (d > 1.6) continue;
                double ux = x - cX[i] * dot, uy = y - cY[i] * dot;
                double un = Math.sqrt(ux * ux + uy * uy) + 1e-9;
                double toward = (ux * LX + uy * LY) / un / ln;
                if (d < 1.0) shade += (-toward * 0.55 * Math.sin(d * Math.PI * 0.95) - 0.12) * cD[i];
                else if (d < 1.25) shade += (0.18 + toward * 0.12) * smooth(1.25, 1.0, d) * cD[i];
                else shade += 0.05 * smooth(1.6, 1.25, d) * cD[i];
            }
            shade *= strength * 1.9;                                                     // make relief read at TV size
            o[0] *= 1 + shade; o[1] *= 1 + shade; o[2] *= 1 + shade;
        }
    }

    /** Saturn's rings (C, B, Cassini division, A) as fine ringlets; the back half hides behind the globe. */
    private static void saturnRings(Bitmap bmp, float cx, float cy, float R) {
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(R * 0.022f);
        RectF o = new RectF();
        float[][] rings = {{1.24f, 1.52f}, {1.53f, 1.95f}, {2.03f, 2.27f}};
        int[] cols = {0x507A6A52, 0xD8DCC79C, 0xB8CBB58A};
        Path globe = new Path();
        globe.addCircle(cx, cy, R, Path.Direction.CW);
        c.save();
        c.rotate(-16, cx, cy);
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) { c.save(); c.clipOutPath(globe); }
            for (int k = 0; k < rings.length; k++) {
                for (float f = rings[k][0]; f < rings[k][1]; f += 0.02f) {
                    float rr = R * f;
                    double v = Math.sin(f * 140) * 0.5 + 0.5;                                     // ringlets
                    int a = (int) (((cols[k] >>> 24) & 0xff) * (0.75 + 0.25 * v));
                    p.setColor((a << 24) | (cols[k] & 0xFFFFFF));
                    o.set(cx - rr, cy - rr * 0.26f, cx + rr, cy + rr * 0.26f);
                    c.drawArc(o, pass == 0 ? 180 : 0, 180, false, p);
                }
            }
            if (pass == 0) c.restore();
        }
        c.restore();
    }

    // ------------------------------------------------------------------ maths

    private static double smooth(double e0, double e1, double v) {
        double t = Math.max(0, Math.min(1, (v - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    private static double ridge(double n) { return 1 - Math.abs(2 * n - 1); }

    private static int clamp(double v) { return (int) Math.max(0, Math.min(255, v * 255)); }

    private static double[] rgb(int c) {
        return new double[]{((c >> 16) & 255) / 255.0, ((c >> 8) & 255) / 255.0, (c & 255) / 255.0};
    }

    private static double[] scalec(double[] c, double k) { return new double[]{c[0] * k, c[1] * k, c[2] * k}; }

    private static double[] mixc(double[] a, double[] b, double t) {
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    private static void mix(double[] o, double[] a, double[] b, double t) {
        o[0] = a[0] + (b[0] - a[0]) * t; o[1] = a[1] + (b[1] - a[1]) * t; o[2] = a[2] + (b[2] - a[2]) * t;
    }

    private static void mixInto(double[] o, double[] b, double t) {
        o[0] += (b[0] - o[0]) * t; o[1] += (b[1] - o[1]) * t; o[2] += (b[2] - o[2]) * t;
    }

    // seamless 3D value noise, sampled on the sphere (no seams, no pole pinching)
    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0x7fffffff) / (double) 0x7fffffff;
    }

    private static double noise(double x, double y, double z) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        double xf = x - xi, yf = y - yi, zf = z - zi;
        double u = xf * xf * (3 - 2 * xf), v = yf * yf * (3 - 2 * yf), w = zf * zf * (3 - 2 * zf);
        double a = lerp(hash(xi, yi, zi), hash(xi + 1, yi, zi), u);
        double b = lerp(hash(xi, yi + 1, zi), hash(xi + 1, yi + 1, zi), u);
        double c = lerp(hash(xi, yi, zi + 1), hash(xi + 1, yi, zi + 1), u);
        double d = lerp(hash(xi, yi + 1, zi + 1), hash(xi + 1, yi + 1, zi + 1), u);
        return lerp(lerp(a, b, v), lerp(c, d, v), w);
    }

    private static double fbm(double x, double y, double z, int oct) {
        double s = 0, amp = 0.5, tot = 0;
        for (int i = 0; i < oct; i++) {
            s += noise(x, y, z) * amp;
            tot += amp;
            x *= 2.03; y *= 2.03; z *= 2.03; amp *= 0.5;
        }
        return s / tot;
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
}
