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

    void set(String group, AppEntry app, boolean in, boolean auto) {
        String id = app.component.flattenToShortString();
        Set<String> add = get("add:" + group), del = get("del:" + group);
        add.remove(id); del.remove(id);
        if (in != auto) (in ? add : del).add(id);    // only store differences from the automatic pick
        prefs.edit().putStringSet("add:" + group, add).putStringSet("del:" + group, del).apply();
    }
}
