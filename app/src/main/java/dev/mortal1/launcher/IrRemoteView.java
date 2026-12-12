package dev.mortal1.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;

import java.util.List;

/**
 * The IR remote screen, drawn to match Android TV Settings with the Mortal-1 theme: a list panel on
 * the left (title, round icons, names, "Mapped"/"Not set"), and a detail panel on the right.
 * Layout is in 1280x720 units, scaled to the screen, using the Settings theme's colours and fonts.
 */
class IrRemoteView extends View {
    interface Host {
        List<IrRemote.Button> buttons();
        boolean isMapped(IrRemote.Button b);
        String mappingText(IrRemote.Button b);
        boolean helperRunning();
        void onSelect(int index);
        void onClear(int index);
        void onClearAll();
        void onBack();
        void sound(int which);
    }

    // Settings theme palette (settingsoverlay/res/values/colors.xml)
    static final int PANEL_LIST = 0xC8040B14, PANEL_DETAIL = 0xC8071622;
    static final int TITLE = 0xFF3FF7FF, TEXT = 0xFFCFEFFF, TEXT_FOCUS = 0xFFFFFFFF;
    static final int SUB = 0x998FC6D6, SUB_FOCUS = 0xCC3FF7FF, ICON_BG = 0xFF0A1C26, ICON_BG_FOCUS = 0xFF3FF7FF;
    static final int DIM = 0xFF4E6470, OK_GREEN = 0xFF6FF0A8, WARN = 0xFFFFB45A;

    enum Mode { BROWSE, LISTEN, DONE, CONFIRM_CLEAR_ALL }

    private final Host host;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL);

    int focus;
    private float scroll;                 // first visible row (smoothed)
    Mode mode = Mode.BROWSE;
    long listenUntil, doneAt;
    String message;                       // transient line in the detail panel
    private long okDownAt = -1;
    private boolean longPressFired;

    IrRemoteView(Context c, Host host) {
        super(c);
        this.host = host;
        setFocusable(true);
        setFocusableInTouchMode(true);
        text.setTypeface(light);
    }

    int rowCount() { return host.buttons().size() + 1; }          // + "Clear all mappings"
    boolean onClearAllRow() { return focus == host.buttons().size(); }

    // ---------------------------------------------------------------- drawing

    @Override protected void onDraw(Canvas c) {
        float sx = getWidth() / 1280f, sy = getHeight() / 720f;
        c.save();
        c.scale(sx, sy);
        drawListPanel(c);
        drawDetailPanel(c);
        c.restore();
        if (mode == Mode.LISTEN || mode == Mode.DONE) postInvalidateOnAnimation();
        else if (Math.abs(scroll - targetScroll()) > 0.01f) postInvalidateOnAnimation();
    }

    private static final float ROW_TOP = 160, ROW_H = 85, VISIBLE = 6.6f;

    private float targetScroll() {
        float max = Math.max(0, rowCount() - VISIBLE);
        float t = focus - 2.5f;
        return Math.max(0, Math.min(max, t));
    }

    private void drawListPanel(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(PANEL_LIST);
        c.drawRect(145, 0, 600, 720, p);

        scroll += (targetScroll() - scroll) * 0.25f;

        c.save();
        c.clipRect(120, ROW_TOP - 8, 630, 720);
        List<IrRemote.Button> bs = host.buttons();
        for (int i = 0; i < rowCount(); i++) {
            float top = ROW_TOP + (i - scroll) * ROW_H;
            if (top < ROW_TOP - ROW_H || top > 720) continue;
            boolean f = i == focus;
            float cy = top + ROW_H / 2f;
            if (f) {
                rect.set(136, top + 2, 610, top + ROW_H - 2);
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(136, 0, 610, 0, 0xE61C5A62, 0x660B2A30, Shader.TileMode.CLAMP));
                c.drawRoundRect(rect, 8, 8, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f);
                p.setColor(TITLE);
                c.drawRoundRect(rect, 8, 8, p);
            }
            float ix = f ? 191 : 200;
            p.setStyle(Paint.Style.FILL);
            p.setColor(f ? ICON_BG_FOCUS : ICON_BG);
            c.drawCircle(ix, cy, 27, p);
            if (i < bs.size()) {
                IrRemote.Button b = bs.get(i);
                drawGlyph(c, b, ix, cy, f ? 0xFF04121A : 0xFFE6F6FF);
                text.setTypeface(light);
                text.setTextSize(21);
                text.setColor(f ? TEXT_FOCUS : TEXT);
                float tx = f ? 236 : 243;
                boolean mapped = host.isMapped(b);
                c.drawText(b.name, tx, cy - 2, text);
                text.setTextSize(15);
                text.setColor(mapped ? (f ? SUB_FOCUS : SUB) : (f ? 0xCCB8D4DE : DIM));
                c.drawText(mapped ? "Mapped" : "Not set", tx, cy + 20, text);
                if (mapped) {
                    p.setColor(f ? TITLE : 0xAA3FF7FF);
                    c.drawCircle(588, cy, 4, p);
                }
            } else {
                drawClearGlyph(c, ix, cy, f ? 0xFF04121A : 0xFFE6F6FF);
                text.setTypeface(light);
                text.setTextSize(21);
                text.setColor(f ? TEXT_FOCUS : TEXT);
                c.drawText("Clear all mappings", f ? 236 : 243, cy + 7, text);
            }
        }
        c.restore();

        // title over the list, like Settings' panel title
        p.setColor(PANEL_LIST);
        text.setTypeface(light);
        text.setTextSize(42);
        text.setColor(TITLE);
        c.drawText("IR remote", 175, 125, text);
    }

    private void drawDetailPanel(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(PANEL_DETAIL);
        c.drawRect(815, 0, 1280, 720, p);

        float x = 846;
        text.setTypeface(light);
        List<IrRemote.Button> bs = host.buttons();
        long now = SystemClock.uptimeMillis();

        if (!host.helperRunning()) {
            title(c, "IR remote", x);
            body(c, x, 200, WARN, "The IR remote helper isn't running.",
                    "It's part of the Mortal-1 firmware (v1.15 or later). Mappings are saved, but they won't work and new buttons can't be learned until it is.");
            return;
        }

        if (onClearAllRow()) {
            title(c, "Clear all", x);
            if (mode == Mode.CONFIRM_CLEAR_ALL)
                body(c, x, 200, WARN, "Press OK again to remove every mapping.", "Press Back to keep them.");
            else
                body(c, x, 200, TEXT, "Removes every button you've mapped.", "Your box's own remote isn't affected.");
            return;
        }

        IrRemote.Button b = bs.get(focus);
        title(c, b.name, x);

        // the button's icon, large
        p.setColor(mode == Mode.LISTEN ? ICON_BG_FOCUS : ICON_BG);
        float cx = x + 46, cy = 236;
        if (mode == Mode.LISTEN) {
            float t = (now % 1400) / 1400f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            for (int k = 0; k < 2; k++) {
                float tt = (t + k * 0.5f) % 1f;
                p.setColor(((int) (180 * (1 - tt)) << 24) | 0x3FF7FF);
                c.drawCircle(cx, cy, 46 + tt * 60, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(ICON_BG_FOCUS);
        }
        c.drawCircle(cx, cy, 46, p);
        c.save();
        c.translate(cx, cy);
        c.scale(1.6f, 1.6f);
        drawGlyph(c, b, 0, 0, mode == Mode.LISTEN ? 0xFF04121A : 0xFFE6F6FF);
        c.restore();

        float y = 330;
        switch (mode) {
            case LISTEN: {
                long left = Math.max(0, (listenUntil - now + 999) / 1000);
                body(c, x, y, TITLE, "Waiting for your remote…",
                        "Point it at the box and press its " + b.name + " button.");
                text.setTextSize(17);
                text.setColor(SUB);
                c.drawText(left + " s  ·  Back to cancel", x, y + 120, text);
                break;
            }
            case DONE:
                body(c, x, y, OK_GREEN, "Mapped", host.mappingText(b));
                if (now - doneAt > 1600) { mode = Mode.BROWSE; message = null; }
                break;
            default:
                if (host.isMapped(b)) {
                    body(c, x, y, TEXT, "Mapped", host.mappingText(b));
                    hint(c, x, 560, "OK  map again", "Hold OK  clear");
                } else {
                    body(c, x, y, TEXT, "Not set",
                            "Press OK, then press " + b.name + " on your remote.");
                    hint(c, x, 560, "OK  map this button", null);
                }
                if (message != null) {
                    text.setTextSize(17);
                    text.setColor(WARN);
                    c.drawText(message, x, 520, text);
                }
        }
    }

    private void title(Canvas c, String s, float x) {
        text.setTypeface(light);
        text.setTextSize(42);
        text.setColor(0xFF45B8BE);
        c.drawText(s, x, 125, text);
    }

    private void body(Canvas c, float x, float y, int color, String head, String detail) {
        text.setTypeface(light);
        text.setTextSize(24);
        text.setColor(color);
        c.drawText(head, x, y, text);
        if (detail == null) return;
        text.setTextSize(18);
        text.setColor(SUB);
        float lineY = y + 34;
        for (String line : wrap(detail, 400)) { c.drawText(line, x, lineY, text); lineY += 26; }
    }

    private void hint(Canvas c, float x, float y, String a, String b) {
        text.setTypeface(regular);
        text.setTextSize(15);
        text.setColor(SUB);
        c.drawText(a, x, y, text);
        if (b != null) c.drawText(b, x, y + 26, text);
    }

    private java.util.List<String> wrap(String s, float width) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String w : s.split(" ")) {
            String t = line.length() == 0 ? w : line + " " + w;
            if (text.measureText(t) > width && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(w); }
            else { line.setLength(0); line.append(t); }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    // ---------------------------------------------------------------- icons

    private void drawGlyph(Canvas c, IrRemote.Button b, float x, float y, int color) {
        p.setShader(null);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(2.4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        switch (b.glyph) {
            case "up": tri(c, x, y - 2, 9, 0); break;
            case "down": tri(c, x, y + 2, 9, 180); break;
            case "left": tri(c, x - 2, y, 9, 270); break;
            case "right": tri(c, x + 2, y, 9, 90); break;
            case "play": tri(c, x + 2, y, 9, 90); break;
            case "rewind": tri(c, x - 5, y, 7, 270); tri(c, x + 4, y, 7, 270); break;
            case "ff": tri(c, x - 4, y, 7, 90); tri(c, x + 5, y, 7, 90); break;
            case "prev": tri(c, x + 2, y, 7, 270); c.drawRect(x - 8, y - 7, x - 5, y + 7, p); break;
            case "next": tri(c, x - 2, y, 7, 90); c.drawRect(x + 5, y - 7, x + 8, y + 7, p); break;
            case "pause": c.drawRect(x - 7, y - 8, x - 2, y + 8, p); c.drawRect(x + 2, y - 8, x + 7, y + 8, p); break;
            case "stop": c.drawRect(x - 7, y - 7, x + 7, y + 7, p); break;
            case "dot": p.setColor(b.color); c.drawCircle(x, y, 10, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(color); c.drawCircle(x, y, 10, p); break;
            case "menu": for (int k = -1; k <= 1; k++) c.drawRect(x - 9, y + k * 6 - 1.2f, x + 9, y + k * 6 + 1.2f, p); break;
            case "guide": for (int r = -1; r <= 1; r++) for (int k = -1; k <= 1; k++) c.drawRect(x + k * 6 - 2, y + r * 6 - 2, x + k * 6 + 2, y + r * 6 + 2, p); break;
            case "back":
                p.setStyle(Paint.Style.STROKE);
                rect.set(x - 7, y - 7, x + 7, y + 7);
                c.drawArc(rect, 200, 260, false, p);
                p.setStyle(Paint.Style.FILL);
                tri(c, x - 7, y - 2, 4.5f, 0);
                break;
            case "last":
                p.setStyle(Paint.Style.STROKE);
                rect.set(x - 7, y - 7, x + 7, y + 7);
                c.drawArc(rect, 120, 300, false, p);
                p.setStyle(Paint.Style.FILL);
                tri(c, x - 4, y + 7, 4.5f, 90);
                break;
            case "display":
                p.setStyle(Paint.Style.STROKE);
                rect.set(x - 10, y - 7, x + 10, y + 6);
                c.drawRoundRect(rect, 2, 2, p);
                c.drawLine(x - 4, y + 9, x + 4, y + 9, p);
                break;
            case "mute":
                path.reset();
                path.moveTo(x - 10, y - 3); path.lineTo(x - 6, y - 3); path.lineTo(x - 1, y - 8);
                path.lineTo(x - 1, y + 8); path.lineTo(x - 6, y + 3); path.lineTo(x - 10, y + 3); path.close();
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(x + 3, y - 4, x + 10, y + 4, p);
                c.drawLine(x + 3, y + 4, x + 10, y - 4, p);
                break;
            case "home":
                path.reset();
                path.moveTo(x, y - 9); path.lineTo(x + 9, y - 1); path.lineTo(x + 6, y - 1); path.lineTo(x + 6, y + 8);
                path.lineTo(x - 6, y + 8); path.lineTo(x - 6, y - 1); path.lineTo(x - 9, y - 1); path.close();
                c.drawPath(path, p);
                break;
            case "power":
                p.setStyle(Paint.Style.STROKE);
                rect.set(x - 8, y - 7, x + 8, y + 9);
                c.drawArc(rect, 300, 300, false, p);
                c.drawLine(x, y - 10, x, y + 1, p);
                break;
            default: {                                   // text glyphs: OK, i, CH+, digits
                text.setTypeface(regular);
                text.setColor(color);
                String s = b.glyph;
                text.setTextSize(s.length() >= 3 ? 12 : s.length() == 2 ? 15 : 19);
                float w = text.measureText(s);
                c.drawText(s, x - w / 2f, y + text.getTextSize() * 0.36f, text);
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawClearGlyph(Canvas c, float x, float y, int color) {
        p.setShader(null);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x - 7, y - 7, x + 7, y + 7, p);
        c.drawLine(x - 7, y + 7, x + 7, y - 7, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** Filled triangle centred on x,y pointing at angle degrees (0 = up). */
    private void tri(Canvas c, float x, float y, float r, float angle) {
        c.save();
        c.rotate(angle, x, y);
        path.reset();
        path.moveTo(x, y - r);
        path.lineTo(x + r * 0.95f, y + r * 0.7f);
        path.lineTo(x - r * 0.95f, y + r * 0.7f);
        path.close();
        c.drawPath(path, p);
        c.restore();
    }

    // ---------------------------------------------------------------- keys

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (mode == Mode.LISTEN) {
            if (code == KeyEvent.KEYCODE_BACK && e.getRepeatCount() == 0) { host.sound(Sfx.BACK); mode = Mode.BROWSE; message = "Cancelled"; invalidate(); }
            return true;                                   // every other key is swallowed while listening
        }
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (mode == Mode.CONFIRM_CLEAR_ALL) mode = Mode.BROWSE;
                if (focus > 0) { focus--; message = null; host.sound(Sfx.CURSOR); invalidate(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (mode == Mode.CONFIRM_CLEAR_ALL) mode = Mode.BROWSE;
                if (focus < rowCount() - 1) { focus++; message = null; host.sound(Sfx.CURSOR); invalidate(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (e.getRepeatCount() == 0) { okDownAt = SystemClock.uptimeMillis(); longPressFired = false; }
                else if (!longPressFired && !onClearAllRow() && SystemClock.uptimeMillis() - okDownAt > 700
                        && host.isMapped(host.buttons().get(focus))) {
                    longPressFired = true;
                    host.onClear(focus);
                }
                return true;
            case KeyEvent.KEYCODE_MENU:
                if (e.getRepeatCount() == 0 && !onClearAllRow() && host.isMapped(host.buttons().get(focus))) host.onClear(focus);
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (e.getRepeatCount() > 0) return true;
                if (mode == Mode.CONFIRM_CLEAR_ALL) { host.sound(Sfx.BACK); mode = Mode.BROWSE; invalidate(); return true; }
                host.onBack();
                return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override public boolean onKeyUp(int code, KeyEvent e) {
        if (mode == Mode.LISTEN) return true;
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A) {
            if (okDownAt < 0) return true;
            okDownAt = -1;
            if (longPressFired) return true;
            if (onClearAllRow()) {
                if (mode == Mode.CONFIRM_CLEAR_ALL) { mode = Mode.BROWSE; host.onClearAll(); }
                else { host.sound(Sfx.SELECT); mode = Mode.CONFIRM_CLEAR_ALL; }
                invalidate();
            } else {
                host.onSelect(focus);
            }
            return true;
        }
        return super.onKeyUp(code, e);
    }
}
