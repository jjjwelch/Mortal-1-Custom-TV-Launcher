package dev.mortal1.launcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The buttons the IR remote screen can map, in remote order, with the Linux key each sends. */
final class IrRemote {
    static final class Button {
        final String id, name, glyph;
        final int key;          // Linux key code sent by m1irmapd (meaning set by its key layout)
        final int color;
        Button(String id, String name, String glyph, int key) { this(id, name, glyph, key, 0); }
        Button(String id, String name, String glyph, int key, int color) {
            this.id = id; this.name = name; this.glyph = glyph; this.key = key; this.color = color;
        }
    }

    static final List<Button> BUTTONS;
    static {
        List<Button> b = new ArrayList<>();
        b.add(new Button("menu", "Menu", "menu", 139));            // MENU
        b.add(new Button("info", "Info", "i", 358));               // INFO
        b.add(new Button("up", "Up", "up", 103));
        b.add(new Button("down", "Down", "down", 108));
        b.add(new Button("left", "Left", "left", 105));
        b.add(new Button("right", "Right", "right", 106));
        b.add(new Button("ok", "OK", "OK", 353));                  // KEY_SELECT -> DPAD_CENTER
        b.add(new Button("guide", "Guide", "guide", 362));         // KEY_PROGRAM -> GUIDE
        b.add(new Button("back", "Back", "back", 158));
        b.add(new Button("red", "Red", "dot", 398, 0xFFE53935));
        b.add(new Button("green", "Green", "dot", 399, 0xFF43A047));
        b.add(new Button("yellow", "Yellow", "dot", 400, 0xFFFDD835));
        b.add(new Button("blue", "Blue", "dot", 401, 0xFF3D6FD8));
        b.add(new Button("stop", "Stop", "stop", 166));            // MEDIA_STOP
        b.add(new Button("display", "Display", "display", 372));   // KEY_ZOOM -> TV_ZOOM_MODE
        b.add(new Button("rewind", "Rewind", "rewind", 168));
        b.add(new Button("play", "Play", "play", 200));            // KEY_PLAYCD -> MEDIA_PLAY
        b.add(new Button("ff", "Fast forward", "ff", 208));
        b.add(new Button("prev", "Previous", "prev", 165));
        b.add(new Button("pause", "Pause", "pause", 201));         // KEY_PAUSECD -> MEDIA_PAUSE
        b.add(new Button("next", "Next", "next", 163));
        b.add(new Button("last", "Last", "last", 405));            // LAST_CHANNEL
        b.add(new Button("mute", "Mute", "mute", 113));
        b.add(new Button("chup", "Channel up", "CH+", 402));
        b.add(new Button("chdown", "Channel down", "CH−", 403));
        for (int i = 1; i <= 9; i++) b.add(new Button(String.valueOf(i), String.valueOf(i), String.valueOf(i), 1 + i));
        b.add(new Button("0", "0", "0", 11));
        b.add(new Button("home", "Home", "home", 172));            // extra: that remote has no Home
        b.add(new Button("power", "Power", "power", 116));         // extra: sleep / wake
        BUTTONS = Collections.unmodifiableList(b);
    }

    private IrRemote() {}
}
