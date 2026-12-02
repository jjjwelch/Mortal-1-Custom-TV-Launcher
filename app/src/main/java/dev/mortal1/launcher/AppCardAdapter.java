package dev.mortal1.launcher;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.graphics.PorterDuff;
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
    interface Options { void options(AppEntry app); }

    private final List<AppEntry> apps;
    private AppEntry moving;                              // card being repositioned (outlined), or null
    private final IconPack pack;
    private final Launcher launcher;
    private final Options options;
    private final int cardW, cardH;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Drawable.ConstantState> THUMBS = new LruCache<>(80);
    private static final float FOCUS_SCALE = 1.15f;
    private static final int[] GLITCH_TINTS = {0x99FF3B6B, 0x993FF7FF, 0x66FFFFFF};
    private final long createdAt = android.os.SystemClock.uptimeMillis();
    private final java.util.Random rnd = new java.util.Random();

    AppCardAdapter(List<AppEntry> apps, IconPack pack, int cardW, int cardH, Launcher launcher, Options options) {
        this.apps = apps; this.pack = pack; this.cardW = cardW; this.cardH = cardH; this.launcher = launcher; this.options = options;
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
        root.setClipChildren(false);
        root.setBackground(null);                 // borderless: the artwork is the card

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
        return new Card(root, img, label, dp);
    }

    @Override public void onBindViewHolder(Card h, int pos) {
        AppEntry app = apps.get(pos);
        h.app = app;
        h.glitchToken++;                                   // cancel any glitch still running on this card
        resetLook(h);
        h.itemView.setForeground(app == moving ? moveOutline(h.dp) : null);
        // the pack's own app always gets our custom G//R art, even if the pack maps an icon for itself
        h.drawableName = IconPack.PACK.equals(app.component.getPackageName()) ? null : pack.drawableFor(app.component);
        h.img.setImageDrawable(null);
        h.label.setText(app.label);
        h.label.setVisibility(View.VISIBLE);
        h.itemView.setOnClickListener(v -> launcher.launch(app));
        // hold OK (long press) or press MENU for the app's options
        h.itemView.setOnLongClickListener(v -> { options.options(app); return true; });
        h.itemView.setOnKeyListener((v, code, e) -> {
            if (code == android.view.KeyEvent.KEYCODE_MENU && e.getAction() == android.view.KeyEvent.ACTION_UP) {
                options.options(app); return true;
            }
            return false;
        });
        h.itemView.setOnFocusChangeListener((v, has) -> h.setFocused(has));
        loadStatic(h, app);
        // cards bound while the grid is opening glitch in, each at its own random moment
        if (android.os.SystemClock.uptimeMillis() - createdAt < 400) glitch(h);
    }

    /** A short burst of jitter, flicker and red/cyan channel flashes, at a random delay. */
    /**
     * A few frames of jitter/tint, then a clean reset. Steps run strictly in order (cumulative times) and
     * each sequence carries a token: binding the card again (or another glitch) cancels the old one, so a
     * late tint step can never land after the reset and leave a logo stuck tinted, dimmed or shifted.
     */
    private void glitch(Card h) {
        View v = h.itemView;
        float dp = h.dp;
        final int token = ++h.glitchToken;
        long at = rnd.nextInt(450);
        int steps = 3 + rnd.nextInt(4);
        for (int i = 0; i < steps; i++) {
            final boolean last = i == steps - 1;
            at += 40 + rnd.nextInt(40);
            main.postDelayed(() -> {
                if (h.glitchToken != token) return;            // superseded
                if (last) { resetLook(h); return; }
                v.setTranslationX((rnd.nextFloat() * 2 - 1) * 10 * dp);
                v.setTranslationY((rnd.nextFloat() * 2 - 1) * 2 * dp);
                v.setAlpha(0.35f + rnd.nextFloat() * 0.65f);
                v.setScaleX((v.hasFocus() ? FOCUS_SCALE : 1f) * (1f + rnd.nextFloat() * 0.06f));
                if (rnd.nextInt(3) == 0) h.img.clearColorFilter();
                else h.img.setColorFilter(GLITCH_TINTS[rnd.nextInt(GLITCH_TINTS.length)], PorterDuff.Mode.SRC_ATOP);
            }, at);
        }
    }

    // ---------------------------------------------------------------- reordering

    List<AppEntry> apps() { return apps; }

    int indexOf(AppEntry a) { return apps.indexOf(a); }

    /** Outline the card being moved (null to finish). */
    void setMoving(AppEntry a) {
        AppEntry old = moving;
        moving = a;
        // set the outline straight on the visible cards (a full rebind could swap the view and drop focus)
        if (rv == null) return;
        for (AppEntry e : new AppEntry[]{old, a}) {
            if (e == null) continue;
            RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(apps.indexOf(e));
            if (vh instanceof Card) vh.itemView.setForeground(e == moving ? moveOutline(((Card) vh).dp) : null);
        }
    }

    private RecyclerView rv;
    @Override public void onAttachedToRecyclerView(RecyclerView r) { rv = r; }
    @Override public void onDetachedFromRecyclerView(RecyclerView r) { rv = null; }

    /** Slide the item at from to position to, shifting the others along. */
    void move(int from, int to) {
        if (from == to || from < 0 || to < 0 || from >= apps.size() || to >= apps.size()) return;
        apps.add(to, apps.remove(from));
        notifyItemMoved(from, to);
    }

    private static Drawable moveOutline(float dp) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(0x223FF7FF);
        g.setStroke((int) (2 * dp), 0xFF3FF7FF, 8 * dp, 4 * dp);   // dashed cyan frame
        g.setCornerRadius(6 * dp);
        return g;
    }

    /** Back to the card's normal look (no tint, no offset, full opacity, scale for its focus state). */
    private static void resetLook(Card h) {
        View v = h.itemView;
        v.setTranslationX(0); v.setTranslationY(0); v.setAlpha(1f);
        float sc = v.hasFocus() ? FOCUS_SCALE : 1f;
        v.setScaleX(sc); v.setScaleY(sc);
        h.img.clearColorFilter();
    }
    }

    @Override public void onViewRecycled(Card h) { h.stopAnim(); }

    private void loadStatic(Card h, AppEntry app) {
        String key = app.component.flattenToShortString();
        Drawable.ConstantState cs = THUMBS.get(key);
        if (cs != null) { show(h, app, cs.newDrawable()); return; }
        Context c = h.itemView.getContext();
        io.execute(() -> {
            Drawable d = pack.isLoaded() && h.drawableName != null ? pack.thumbnail(h.drawableName) : null;
            boolean fromPack = d != null;
            if (d == null) d = GlitchArt.thumbnail(c, GlitchArt.logo(c, app));
            Drawable fd = d;
            if (fd != null && fd.getConstantState() != null) THUMBS.put(key, fd.getConstantState());
            main.post(() -> { if (h.app == app) { show(h, app, fd); h.fromPack = fromPack; } });
        });
    }

    private void show(Card h, AppEntry app, Drawable d) {
        h.img.setImageDrawable(d);
        // every banner (pack or generated) carries the app name; the caption is only a last resort
        h.label.setVisibility(d != null ? View.GONE : View.VISIBLE);
    }

    final class Card extends RecyclerView.ViewHolder {
        final ImageView img; final TextView label; final float dp;
        AppEntry app; String drawableName; boolean fromPack;
        int glitchToken;
        private Drawable anim;

        Card(View v, ImageView img, TextView label, float dp) {
            super(v); this.img = img; this.label = label; this.dp = dp;
        }

        void setFocused(boolean f) {
            itemView.animate().scaleX(f ? FOCUS_SCALE : 1f).scaleY(f ? FOCUS_SCALE : 1f).setDuration(140).start();
            itemView.setTranslationZ(f ? 12 * dp : 0);   // draw above its neighbours while enlarged
            if (f) startAnim(); else stopAnim();
        }

        private void startAnim() {
            AppEntry forApp = app;
            if (forApp == null) return;
            Context c = itemView.getContext();
            io.execute(() -> {
                Drawable d = drawableName != null && pack.isLoaded()
                        ? pack.animated(drawableName)
                        : new GlitchArt.Animated(GlitchArt.logo(c, forApp));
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
