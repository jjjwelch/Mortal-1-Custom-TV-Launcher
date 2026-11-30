package dev.mortal1.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Finds launchable apps. TV (leanback) activities win over phone launcher activities of the same package. */
final class AppRepository {
    private final Context context;

    AppRepository(Context context) { this.context = context.getApplicationContext(); }

    List<AppEntry> load() {
        PackageManager pm = context.getPackageManager();
        Map<String, AppEntry> byPackage = new LinkedHashMap<>();
        collect(pm, Intent.CATEGORY_LEANBACK_LAUNCHER, true, byPackage);
        collect(pm, Intent.CATEGORY_LAUNCHER, false, byPackage);
        byPackage.remove(context.getPackageName());   // don't list ourselves
        return new ArrayList<>(byPackage.values());
    }

    private void collect(PackageManager pm, String category, boolean tv, Map<String, AppEntry> out) {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(category);
        for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (out.containsKey(pkg)) continue;
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            CharSequence label = ri.loadLabel(pm);
            long installed = 0;
            try {
                PackageInfo pi = pm.getPackageInfo(pkg, 0);
                installed = pi.firstInstallTime;
            } catch (PackageManager.NameNotFoundException ignored) { }
            boolean system = (ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            out.put(pkg, new AppEntry(new ComponentName(pkg, ri.activityInfo.name),
                    label == null ? pkg : label.toString(), tv, system, ai.category, installed));
        }
    }
}
