package dev.mortal1.launcher;

import android.content.ComponentName;
import android.content.Intent;

/** One launchable app on the box. */
final class AppEntry {
    final ComponentName component;
    final String label;
    final boolean isTvApp;      // has a LEANBACK_LAUNCHER activity
    final boolean isSystem;
    final int appCategory;      // ApplicationInfo.category
    final long installed;       // first install time, for "newest" ordering
    String sector;              // assigned by Sectors

    AppEntry(ComponentName component, String label, boolean isTvApp, boolean isSystem, int appCategory, long installed) {
        this.component = component;
        this.label = label;
        this.isTvApp = isTvApp;
        this.isSystem = isSystem;
        this.appCategory = appCategory;
        this.installed = installed;
    }

    Intent launchIntent() {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(isTvApp ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER);
        i.setComponent(component);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return i;
    }
}
