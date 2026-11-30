package dev.mortal1.launcher;

import android.content.pm.ApplicationInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Groups apps into star-map sectors. The icon pack's own categories come first. */
final class Sectors {
    /** Display order = order along the orbit menu (All Apps first). */
    static final List<String> ORDER = Arrays.asList(
            "Streaming", "Players", "Music", "Games", "Sports", "News",
            "Browsers", "Photos", "Fitness", "VPNs", "Tools", "System", "Other");

    static String assign(AppEntry app, IconPack pack) {
        String fromPack = pack.categoryFor(pack.drawableFor(app.component));
        if (fromPack != null && ORDER.contains(fromPack)) return fromPack;
        String pkg = app.component.getPackageName();
        if (pkg.equals("com.android.tv.settings") || pkg.startsWith("com.android.") && app.isSystem) return "System";
        switch (app.appCategory) {
            case ApplicationInfo.CATEGORY_VIDEO: return "Streaming";
            case ApplicationInfo.CATEGORY_AUDIO: return "Music";
            case ApplicationInfo.CATEGORY_GAME: return "Games";
            case ApplicationInfo.CATEGORY_IMAGE: return "Photos";
            case ApplicationInfo.CATEGORY_NEWS: return "News";
            case ApplicationInfo.CATEGORY_PRODUCTIVITY:
            case ApplicationInfo.CATEGORY_MAPS: return "Tools";
            default: return app.isSystem ? "System" : "Other";
        }
    }

    /** Every app in one grid. */
    static final String ALL = "All Apps";
    /** Quick-access groups at the top of the menu: Streaming + Players, and Music. */
    static final String VIDEO = "Video Apps", MUSIC = "Music Apps";

    /** Video Apps, Music Apps, All Apps, then sector -> apps in ORDER; empty groups dropped, apps sorted by label. */
    static Map<String, List<AppEntry>> group(List<AppEntry> apps, IconPack pack) {
        Map<String, List<AppEntry>> out = new LinkedHashMap<>();
        List<AppEntry> all = new ArrayList<>(apps);
        all.sort((x, y) -> x.label.compareToIgnoreCase(y.label));
        List<AppEntry> video = new ArrayList<>(), music = new ArrayList<>();
        out.put(VIDEO, video);
        out.put(MUSIC, music);
        out.put(ALL, all);
        for (String s : ORDER) out.put(s, new ArrayList<>());
        for (AppEntry a : apps) {
            a.sector = assign(a, pack);
            out.get(a.sector).add(a);
            if (a.sector.equals("Streaming") || a.sector.equals("Players")) video.add(a);
            else if (a.sector.equals("Music")) music.add(a);
        }
        out.values().forEach(l -> l.sort((x, y) -> x.label.compareToIgnoreCase(y.label)));
        out.values().removeIf(List::isEmpty);
        return out;
    }
}
