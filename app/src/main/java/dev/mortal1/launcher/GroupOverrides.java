package dev.mortal1.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * The user's own choices for the quick-access groups (Video Apps, Music Apps): apps added by hand
 * and auto-picked apps taken out. Stored per app component in SharedPreferences.
 */
final class GroupOverrides {
    static final String[] GROUPS = {Sectors.VIDEO, Sectors.MUSIC};
    private final SharedPreferences prefs;

    GroupOverrides(Context c) { prefs = c.getSharedPreferences("groups", Context.MODE_PRIVATE); }

    private Set<String> get(String key) { return new HashSet<>(prefs.getStringSet(key, new HashSet<>())); }

    /** Final membership: auto choice, unless the user said otherwise. */
    boolean contains(String group, AppEntry app, boolean auto) {
        String id = app.component.flattenToShortString();
        if (get("add:" + group).contains(id)) return true;
        if (get("del:" + group).contains(id)) return false;
        return auto;
    }

    /** The user's own order for a grid (from MOVE); apps not in it keep their place after the ordered ones. */
    void applyOrder(String group, java.util.List<AppEntry> apps) {
        String saved = prefs.getString("order:" + group, null);
        if (saved == null) return;
        java.util.Map<String, Integer> rank = new java.util.HashMap<>();
        String[] ids = saved.split("\n");
        for (int i = 0; i < ids.length; i++) rank.put(ids[i], i);
        java.util.List<AppEntry> copy = new java.util.ArrayList<>(apps);
        apps.sort((x, y) -> {
            Integer rx = rank.get(x.component.flattenToShortString()), ry = rank.get(y.component.flattenToShortString());
            if (rx != null && ry != null) return rx - ry;
            if (rx != null) return -1;
            if (ry != null) return 1;
            return copy.indexOf(x) - copy.indexOf(y);       // unordered apps stay alphabetical, at the end
        });
    }

    void saveOrder(String group, java.util.List<AppEntry> apps) {
        StringBuilder sb = new StringBuilder();
        for (AppEntry a : apps) sb.append(a.component.flattenToShortString()).append('\n');
        prefs.edit().putString("order:" + group, sb.toString()).apply();
    }

    void set(String group, AppEntry app, boolean in, boolean auto) {
        String id = app.component.flattenToShortString();
        Set<String> add = get("add:" + group), del = get("del:" + group);
        add.remove(id); del.remove(id);
        if (in != auto) (in ? add : del).add(id);    // only store differences from the automatic pick
        prefs.edit().putStringSet("add:" + group, add).putStringSet("del:" + group, del).apply();
    }
}
