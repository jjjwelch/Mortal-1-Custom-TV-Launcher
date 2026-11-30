package dev.mortal1.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Drawable;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads the installed Glitch Reflections TV icon pack (nothing is copied into this app).
 * appfilter.xml maps ComponentInfo{pkg/activity} -> drawable; catalog.json gives each
 * drawable a category (the star-map sectors) and a static thumbnail.
 */
final class IconPack {
    static final String PACK = "dev.glitchreflections.tv";
    private static final String TAG = "Mortal1.IconPack";

    private Resources res;
    private Context packContext;
    private final Map<String, String> byComponent = new HashMap<>();
    private final Map<String, String> byPackage = new HashMap<>();
    private final Map<String, String> categoryOf = new HashMap<>();
    private final Map<String, String> thumbOf = new HashMap<>();

    boolean load(Context context) {
        try {
            packContext = context.createPackageContext(PACK, 0);
            res = packContext.getResources();
        } catch (PackageManager.NameNotFoundException e) {
            Log.i(TAG, "icon pack not installed");
            return false;
        }
        loadAppfilter();
        loadCatalog();
        Log.i(TAG, "mappings=" + byComponent.size() + " categories=" + categoryOf.size());
        return true;
    }

    boolean isLoaded() { return res != null; }

    private void loadAppfilter() {
        int id = res.getIdentifier("appfilter", "xml", PACK);
        if (id == 0) return;
        try (XmlResourceParser p = res.getXml(id)) {
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev != XmlPullParser.START_TAG || !"item".equals(p.getName())) continue;
                String comp = p.getAttributeValue(null, "component");
                String draw = p.getAttributeValue(null, "drawable");
                if (comp == null || draw == null || !comp.startsWith("ComponentInfo{")) continue;
                String inner = comp.substring(14, comp.length() - (comp.endsWith("}") ? 1 : 0));
                byComponent.put(inner, draw);
                int slash = inner.indexOf('/');
                if (slash > 0) byPackage.putIfAbsent(inner.substring(0, slash), draw);
            }
        } catch (Exception e) {
            Log.w(TAG, "appfilter", e);
        }
    }

    private void loadCatalog() {
        try (InputStream in = packContext.getAssets().open("catalog.json")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) bo.write(buf, 0, n);
            JSONArray icons = new JSONObject(bo.toString("UTF-8")).getJSONArray("icons");
            for (int i = 0; i < icons.length(); i++) {
                JSONObject o = icons.getJSONObject(i);
                String d = o.optString("drawable", null);
                if (d == null) continue;
                categoryOf.put(d, o.optString("category", "Other"));
                String t = o.optString("thumbnail", null);
                if (t != null) thumbOf.put(d, t);
            }
        } catch (Exception e) {
            Log.w(TAG, "catalog", e);
        }
    }

    /** Drawable name for this app, exact activity first, then any mapping for its package. */
    String drawableFor(ComponentName c) {
        if (res == null) return null;
        String d = byComponent.get(c.getPackageName() + "/" + c.getClassName());
        return d != null ? d : byPackage.get(c.getPackageName());
    }

    String categoryFor(String drawable) {
        return drawable == null ? null : categoryOf.get(drawable);
    }

    /** Static thumbnail (cheap, used for unfocused cards). */
    Drawable thumbnail(String drawable) {
        if (drawable == null) return null;
        String t = thumbOf.get(drawable);
        Drawable d = t != null ? decode(t, false) : null;
        return d != null ? d : decode(drawable, false);
    }

    /** Animated banner (AnimatedImageDrawable when the resource is an animated WebP), focused card only. */
    Drawable animated(String drawable) {
        return drawable == null ? null : decode(drawable, true);
    }

    private Drawable decode(String name, boolean animated) {
        int id = res.getIdentifier(name, "drawable", PACK);
        if (id == 0) return null;
        try {
            ImageDecoder.Source src = ImageDecoder.createSource(res, id);
            return ImageDecoder.decodeDrawable(src, (decoder, info, s) -> {
                decoder.setTargetSize(320, 180);
                if (!animated) decoder.setAllocator(ImageDecoder.ALLOCATOR_DEFAULT);
            });
        } catch (Exception e) {
            try { return res.getDrawable(id, null); } catch (Exception ignored) { return null; }
        }
    }
}
