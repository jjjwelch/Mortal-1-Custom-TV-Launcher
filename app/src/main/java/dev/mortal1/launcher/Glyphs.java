package dev.mortal1.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Line-art sector icons, drawn inside the menu's icon discs. s = half-size of the glyph box. */
final class Glyphs {
    private Glyphs() {}

    static void draw(Canvas c, String sector, float x, float y, float s, int color, float stroke, Paint p, Path path, RectF r) {
        p.setShader(null);
        p.setColor(color);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        path.reset();
        switch (sector) {
            case Sectors.ALL: {                                   // 3x3 grid of dots
                p.setStyle(Paint.Style.FILL);
                for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++)
                    c.drawCircle(x + i * s * 0.62f, y + j * s * 0.62f, s * 0.15f, p);
                return;
            }
            case Sectors.VIDEO:
            case "Streaming":                                      // screen with play arrow
                r.set(x - s, y - s * 0.7f, x + s, y + s * 0.55f);
                c.drawRoundRect(r, s * 0.15f, s * 0.15f, p);
                c.drawLine(x - s * 0.4f, y + s * 0.85f, x + s * 0.4f, y + s * 0.85f, p);
                path.moveTo(x - s * 0.25f, y - s * 0.38f); path.lineTo(x + s * 0.35f, y - s * 0.07f);
                path.lineTo(x - s * 0.25f, y + s * 0.24f); path.close();
                c.drawPath(path, p);
                return;
            case "Players":                                        // film strip
                r.set(x - s * 0.75f, y - s, x + s * 0.75f, y + s);
                c.drawRect(r, p);
                c.drawLine(x - s * 0.35f, y - s, x - s * 0.35f, y + s, p);
                c.drawLine(x + s * 0.35f, y - s, x + s * 0.35f, y + s, p);
                for (int i = -1; i <= 1; i++) {
                    c.drawLine(x - s * 0.75f, y + i * s * 0.5f, x - s * 0.35f, y + i * s * 0.5f, p);
                    c.drawLine(x + s * 0.35f, y + i * s * 0.5f, x + s * 0.75f, y + i * s * 0.5f, p);
                }
                return;
            case Sectors.MUSIC:
            case "Music":                                          // beamed notes
                c.drawLine(x - s * 0.45f, y - s * 0.55f, x - s * 0.45f, y + s * 0.6f, p);
                c.drawLine(x + s * 0.65f, y - s * 0.8f, x + s * 0.65f, y + s * 0.35f, p);
                c.drawLine(x - s * 0.45f, y - s * 0.55f, x + s * 0.65f, y - s * 0.8f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x - s * 0.68f, y + s * 0.62f, s * 0.26f, p);
                c.drawCircle(x + s * 0.42f, y + s * 0.37f, s * 0.26f, p);
                return;
            case "Games":                                          // gamepad
                r.set(x - s, y - s * 0.5f, x + s, y + s * 0.6f);
                c.drawRoundRect(r, s * 0.45f, s * 0.45f, p);
                c.drawLine(x - s * 0.62f, y, x - s * 0.22f, y, p);
                c.drawLine(x - s * 0.42f, y - s * 0.2f, x - s * 0.42f, y + s * 0.2f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x + s * 0.38f, y - s * 0.1f, s * 0.1f, p);
                c.drawCircle(x + s * 0.6f, y + s * 0.12f, s * 0.1f, p);
                return;
            case "Sports":                                         // ball
                c.drawCircle(x, y, s * 0.9f, p);
                r.set(x - s * 1.6f, y - s * 0.9f, x + s * 0.2f, y + s * 0.9f);
                c.drawArc(r, -50, 100, false, p);
                r.set(x - s * 0.2f, y - s * 0.9f, x + s * 1.6f, y + s * 0.9f);
                c.drawArc(r, 130, 100, false, p);
                return;
            case "News":                                           // page with lines
                r.set(x - s * 0.8f, y - s, x + s * 0.8f, y + s);
                c.drawRoundRect(r, s * 0.12f, s * 0.12f, p);
                for (int i = 0; i < 4; i++)
                    c.drawLine(x - s * 0.45f, y - s * 0.5f + i * s * 0.33f, x + (i == 3 ? 0.05f : 0.45f) * s, y - s * 0.5f + i * s * 0.33f, p);
                return;
            case "Browsers":                                       // globe
                c.drawCircle(x, y, s * 0.92f, p);
                r.set(x - s * 0.42f, y - s * 0.92f, x + s * 0.42f, y + s * 0.92f);
                c.drawOval(r, p);
                c.drawLine(x - s * 0.92f, y, x + s * 0.92f, y, p);
                return;
            case "Photos":                                         // landscape in a frame
                r.set(x - s, y - s * 0.75f, x + s, y + s * 0.75f);
                c.drawRoundRect(r, s * 0.12f, s * 0.12f, p);
                path.moveTo(x - s * 0.8f, y + s * 0.55f); path.lineTo(x - s * 0.2f, y - s * 0.1f);
                path.lineTo(x + s * 0.2f, y + s * 0.3f); path.lineTo(x + s * 0.45f, y + s * 0.05f);
                path.lineTo(x + s * 0.8f, y + s * 0.55f);
                c.drawPath(path, p);
                c.drawCircle(x + s * 0.45f, y - s * 0.35f, s * 0.14f, p);
                return;
            case "Fitness":                                        // pulse line
                path.moveTo(x - s, y); path.lineTo(x - s * 0.45f, y); path.lineTo(x - s * 0.2f, y - s * 0.75f);
                path.lineTo(x + s * 0.15f, y + s * 0.75f); path.lineTo(x + s * 0.4f, y); path.lineTo(x + s, y);
                c.drawPath(path, p);
                return;
            case "VPNs":                                           // shield
                path.moveTo(x, y - s); path.lineTo(x + s * 0.8f, y - s * 0.65f);
                path.quadTo(x + s * 0.8f, y + s * 0.55f, x, y + s);
                path.quadTo(x - s * 0.8f, y + s * 0.55f, x - s * 0.8f, y - s * 0.65f); path.close();
                c.drawPath(path, p);
                return;
            case "Tools":                                          // hex nut
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI / 3 * i + Math.PI / 6;
                    float px = (float) (x + Math.cos(a) * s * 0.92f), py = (float) (y + Math.sin(a) * s * 0.92f);
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                path.close();
                c.drawPath(path, p);
                c.drawCircle(x, y, s * 0.35f, p);
                return;
            case "System": {                                       // gear
                c.drawCircle(x, y, s * 0.6f, p);
                c.drawCircle(x, y, s * 0.22f, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    c.drawLine((float) (x + Math.cos(a) * s * 0.6f), (float) (y + Math.sin(a) * s * 0.6f),
                            (float) (x + Math.cos(a) * s * 0.95f), (float) (y + Math.sin(a) * s * 0.95f), p);
                }
                return;
            }
            case "Sound1":
            case "Sound2":
            case "Sound3":
            case "SoundOff": {                                     // speaker, with 1-3 waves or a cross
                float bx = x - s * 0.45f;
                path.moveTo(bx - s * 0.55f, y - s * 0.28f);
                path.lineTo(bx - s * 0.2f, y - s * 0.28f);
                path.lineTo(bx + s * 0.25f, y - s * 0.7f);
                path.lineTo(bx + s * 0.25f, y + s * 0.7f);
                path.lineTo(bx - s * 0.2f, y + s * 0.28f);
                path.lineTo(bx - s * 0.55f, y + s * 0.28f);
                path.close();
                c.drawPath(path, p);
                float wx = x + s * 0.05f;
                if (!sector.equals("SoundOff")) {
                    int waves = sector.charAt(5) - '0';
                    for (int i = 1; i <= waves; i++) {
                        float rr = s * 0.3f * i;
                        r.set(wx - rr, y - rr, wx + rr, y + rr);
                        c.drawArc(r, -45, 90, false, p);
                    }
                } else {
                    float cx = x + s * 0.45f, d = s * 0.3f;
                    c.drawLine(cx - d, y - d, cx + d, y + d, p);
                    c.drawLine(cx - d, y + d, cx + d, y - d, p);
                }
                return;
            }
            default:                                               // four-point star
                path.moveTo(x, y - s); path.quadTo(x, y, x + s, y); path.quadTo(x, y, x, y + s);
                path.quadTo(x, y, x - s, y); path.quadTo(x, y, x, y - s); path.close();
                c.drawPath(path, p);
        }
    }
}
