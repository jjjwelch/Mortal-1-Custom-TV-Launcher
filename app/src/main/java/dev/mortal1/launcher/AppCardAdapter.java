package dev.mortal1.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 16:9 app cards. Unfocused cards show a static thumbnail; only the focused card animates. */
final class AppCardAdapter extends RecyclerView.Adapter<AppCardAdapter.Card> {
    interface Launcher { void launch(AppEntry app); }

    private final List<AppEntry> apps;
    private final IconPack pack;
    private final Launcher launcher;
    private final int cardW, cardH;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Drawable.ConstantState> THUMBS = new LruCache<>(80);

    AppCardAdapter(List<AppEntry> apps, IconPack pack, int cardW, int cardH, Launcher launcher) {
        this.apps = apps; this.pack = pack; this.cardW = cardW; this.cardH = cardH; this.launcher = launcher;
    }

    @Override public int getItemCount() { return apps.size(); }

    @Override public Card onCreateViewHolder(ViewGroup parent, int type) {
        Context c = parent.getContext();
        float dp = c.getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(c);
        RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(cardW, cardH);
        int m = (int) (8 * dp);
        lp.setMargins(m, m, m, m);
        root.setLayoutParams(lp);
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        root.setClipToOutline(true);

        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF0B1020, 0xFF05060C});
        bg.setCornerRadius(6 * dp);
        bg.setStroke((int) (1 * dp), 0x553FF7FF);
        root.setBackground(bg);

        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(img, new FrameLayout.LayoutParams(-1, -1));

        TextView label = new TextView(c);
        label.setTextColor(Color.WHITE);
        label.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        label.setTextSize(11);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setPadding(m, m, m, m);
        root.addView(label, new FrameLayout.LayoutParams(-1, -1));
        return new Card(root, img, label, bg, dp);
    }

    @Override public void onBindViewHolder(Card h, int pos) {
        AppEntry app = apps.get(pos);
        h.app = app;
        h.drawableName = pack.drawableFor(app.component);
        h.img.setImageDrawable(null);
        h.label.setText(app.label);
        h.label.setVisibility(View.VISIBLE);
        h.itemView.setOnClickListener(v -> launcher.launch(app));
        h.itemView.setOnFocusChangeListener((v, has) -> h.setFocused(has));
        loadStatic(h, app);
    }

    @Override public void onViewRecycled(Card h) { h.stopAnim(); }

    private void loadStatic(Card h, AppEntry app) {
        String key = app.component.flattenToShortString();
        Drawable.ConstantState cs = THUMBS.get(key);
        if (cs != null) { show(h, app, cs.newDrawable()); return; }
        Context c = h.itemView.getContext();
        io.execute(() -> {
            Drawable d = pack.isLoaded() ? pack.thumbnail(h.drawableName) : null;
            boolean fromPack = d != null;
            if (d == null) d = fallback(c, app);
            Drawable fd = d;
            if (fd != null && fd.getConstantState() != null) THUMBS.put(key, fd.getConstantState());
            main.post(() -> { if (h.app == app) { show(h, app, fd); h.fromPack = fromPack; } });
        });
    }

    private void show(Card h, AppEntry app, Drawable d) {
        h.img.setImageDrawable(d);
        // pack banners already carry the app name in the artwork; fallback icons get a caption
        boolean packArt = h.drawableName != null;
        h.label.setVisibility(packArt && d != null ? View.GONE : View.VISIBLE);
        h.label.setGravity(packArt ? Gravity.CENTER : Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    }

    /** No glitch icon: the app's own TV banner, else its launcher icon. */
    private static Drawable fallback(Context c, AppEntry app) {
        PackageManager pm = c.getPackageManager();
        try {
            Drawable b = pm.getActivityBanner(app.component);
            if (b == null) b = pm.getApplicationBanner(app.component.getPackageName());
            if (b != null) return b;
            return pm.getActivityIcon(app.component);
        } catch (Exception e) {
            return null;
        }
    }

    final class Card extends RecyclerView.ViewHolder {
        final ImageView img; final TextView label; final GradientDrawable bg; final float dp;
        AppEntry app; String drawableName; boolean fromPack;
        private Drawable anim;

        Card(View v, ImageView img, TextView label, GradientDrawable bg, float dp) {
            super(v); this.img = img; this.label = label; this.bg = bg; this.dp = dp;
        }

        void setFocused(boolean f) {
            itemView.animate().scaleX(f ? 1.10f : 1f).scaleY(f ? 1.10f : 1f).setDuration(120).start();
            itemView.setElevation(f ? 12 * dp : 0);
            bg.setStroke((int) ((f ? 2.5f : 1f) * dp), f ? 0xFFFF3B6B : 0x553FF7FF);
            if (f) startAnim(); else stopAnim();
        }

        private void startAnim() {
            if (drawableName == null || !pack.isLoaded()) return;
            AppEntry forApp = app;
            io.execute(() -> {
                Drawable d = pack.animated(drawableName);
                main.post(() -> {
                    if (app != forApp || !itemView.hasFocus() || d == null) return;
                    anim = d;
                    img.setImageDrawable(d);
                    if (d instanceof Animatable) ((Animatable) d).start();
                });
            });
        }

        void stopAnim() {
            if (anim instanceof Animatable) ((Animatable) anim).stop();
            if (anim != null && app != null) {
                anim = null;
                Drawable.ConstantState cs = THUMBS.get(app.component.flattenToShortString());
                if (cs != null) img.setImageDrawable(cs.newDrawable());
            }
        }
    }
}
