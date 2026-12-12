package dev.mortal1.launcher;

import android.app.PendingIntent;
import android.app.slice.Slice;
import android.app.slice.SliceManager;
import android.app.slice.SliceProvider;
import android.app.slice.SliceSpec;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The page Android TV Settings shows for its "IR remote" entry (a partner customization entry can
 * only be a slice). Built in TV Settings' own slice format (twopanelsettings PreferenceSliceBuilder):
 * a screen title and a row that opens IrRemoteActivity.
 */
public class IrRemoteSlices extends SliceProvider {
    static final Uri URI = Uri.parse("content://dev.mortal1.launcher.slices/ir_remote");
    private static final SliceSpec LIST = new SliceSpec("androidx.slice.LIST", 1);
    private static final List<String> NONE = Collections.emptyList();

    @Override public boolean onCreate() {
        grant(getContext());
        return true;
    }

    /** Lets TV Settings read the slice without a permission prompt. */
    static void grant(Context c) {
        try {
            SliceManager sm = c.getSystemService(SliceManager.class);
            if (sm != null) sm.grantSlicePermission("com.android.tv.settings", URI);
        } catch (RuntimeException ignored) {}
    }

    @Override public Slice onBindSlice(Uri uri, java.util.Set<SliceSpec> specs) {
        Context c = getContext();
        Slice.Builder b = new Slice.Builder(uri, LIST);
        b.addLong(System.currentTimeMillis(), "millis", Collections.singletonList("last_updated"));

        Slice.Builder title = new Slice.Builder(b);
        title.addText("IR remote", null, Collections.singletonList("title"));
        title.addHints(Collections.singletonList("list_item"));
        b.addSubSlice(title.build(), "TYPE_PREFERENCE_SCREEN_TITLE");

        int mapped = countMapped(c);
        boolean running = new File("/data/misc/mortal1/ir_ready").exists();
        Intent open = new Intent(c, IrRemoteActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        b.addSubSlice(row(b, "ir_map", "Map remote buttons",
                mapped == 0 ? "Teach the box another remote's buttons"
                        : mapped + " of " + IrRemote.BUTTONS.size() + " buttons mapped", pi, true), "TYPE_PREFERENCE");

        if (!running)
            b.addSubSlice(row(b, "ir_helper", "IR helper not running",
                    "Mapped buttons work once the Mortal-1 firmware's IR helper is running", null, false), "TYPE_PREFERENCE");
        return b.build();
    }

    private static Slice row(Slice.Builder parent, String key, String title, String summary, PendingIntent action, boolean enabled) {
        Slice.Builder r = new Slice.Builder(parent);
        r.addText(title, null, Collections.singletonList("title"));
        r.addText(summary, null, NONE);
        r.addText(key, "TAG_KEY", Collections.singletonList("keywords"));
        r.addInt(enabled ? 1 : 0, "SUBTYPE_IS_ENABLED", NONE);
        r.addInt(enabled ? 1 : 0, "SUBTYPE_IS_SELECTABLE", NONE);
        if (action != null) {
            Slice.Builder content = new Slice.Builder(r);
            content.addText(title, null, Collections.singletonList("title"));
            Slice.Builder holder = new Slice.Builder(r);
            holder.addHints(Arrays.asList("title", "shortcut"));
            holder.addAction(action, content.build(), null);
            r.addSubSlice(holder.build(), "SUBTYPE_INTENT");
        }
        r.addHints(Collections.singletonList("list_item"));
        return r.build();
    }

    private static int countMapped(Context c) {
        try {
            int n = 0;
            for (String l : Files.readAllLines(new File(c.getFilesDir(), "irmap.txt").toPath()))
                if (l.trim().split("\\s+").length >= 4) n++;
            return n;
        } catch (Exception e) { return 0; }
    }
}
