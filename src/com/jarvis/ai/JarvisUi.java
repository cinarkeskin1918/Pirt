package com.jarvis.ai;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * Centralized Flagship Design System for J.A.R.V.I.S. AI.
 * Provides custom Plus Jakarta Sans / JetBrains Mono typography,
 * tonal elevation surfaces, ripple feedback, tactile OptionCards,
 * custom PillToggles, and branded Glassmorphic Modals.
 */
public final class JarvisUi {

    public static final int VOID = Color.parseColor("#04070F");
    public static final int SURFACE = Color.parseColor("#0C1220");
    public static final int SURFACE_ALT = Color.parseColor("#131B2E");
    public static final int SURFACE_ACTIVE = Color.parseColor("#10253F");
    public static final int HAIRLINE = Color.parseColor("#1B263E");
    public static final int CYAN = Color.parseColor("#00E5FF");
    public static final int SKY = Color.parseColor("#38BDF8");
    public static final int INDIGO = Color.parseColor("#818CF8");
    public static final int EMERALD = Color.parseColor("#10B981");
    public static final int AMBER = Color.parseColor("#F59E0B");
    public static final int ROSE = Color.parseColor("#F43F5E");
    public static final int TEXT_PRI = Color.parseColor("#F8FAFC");
    public static final int TEXT_SEC = Color.parseColor("#94A3B8");
    public static final int TEXT_MUTED = Color.parseColor("#64748B");

    public static final int BTN_PRIMARY = 0;
    public static final int BTN_TONAL = 1;
    public static final int BTN_DANGER = 2;

    private static Typeface tfMedium, tfSemiBold, tfBold, tfMono;

    public static void initFonts(Context ctx) {
        if (tfMedium != null) return;
        try {
            tfMedium = Typeface.createFromAsset(ctx.getAssets(), "fonts/PlusJakartaSans-Medium.ttf");
            tfSemiBold = Typeface.createFromAsset(ctx.getAssets(), "fonts/PlusJakartaSans-SemiBold.ttf");
            tfBold = Typeface.createFromAsset(ctx.getAssets(), "fonts/PlusJakartaSans-Bold.ttf");
            tfMono = Typeface.createFromAsset(ctx.getAssets(), "fonts/JetBrainsMono-Medium.ttf");
        } catch (Throwable t) {
            tfMedium = Typeface.SANS_SERIF;
            tfSemiBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
            tfBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
            tfMono = Typeface.MONOSPACE;
        }
    }

    public static Typeface fontMedium(Context ctx) { initFonts(ctx); return tfMedium; }
    public static Typeface fontSemiBold(Context ctx) { initFonts(ctx); return tfSemiBold; }
    public static Typeface fontBold(Context ctx) { initFonts(ctx); return tfBold; }
    public static Typeface fontMono(Context ctx) { initFonts(ctx); return tfMono; }

    public static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public static void haptic(View v) {
        if (v != null) {
            try { v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); } catch (Throwable ignored) {}
        }
    }

    public static void animateFadeIn(View v) {
        if (v == null) return;
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 6));
        v.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(170)
            .setInterpolator(new DecelerateInterpolator())
            .start();
    }

    public static Drawable cardBg(Context ctx, int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        if (strokeColor != 0) gd.setStroke(dp(ctx, 1), strokeColor);
        gd.setCornerRadius(dp(ctx, radiusDp));
        return gd;
    }

    public static Drawable ripple(Context ctx, Drawable content, int radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(ctx, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#2AFFFFFF")), content, mask);
    }

    public static View iconCircle(Context ctx, int iconRes, int iconTint, int bgColor, int sizeDp) {
        FrameLayout frame = new FrameLayout(ctx);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(bgColor);
        frame.setBackground(bg);

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        iv.setColorFilter(iconTint);
        int pad = dp(ctx, Math.max(6, sizeDp / 4));
        iv.setPadding(pad, pad, pad, pad);
        frame.addView(iv, new FrameLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp)));
        return frame;
    }

    public static LinearLayout sectionCard(Context ctx, LinearLayout parent, String title, int iconRes) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(cardBg(ctx, SURFACE, HAIRLINE, 20));
        card.setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 14);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(0, 0, 0, dp(ctx, 10));

        if (iconRes != 0) {
            ImageView iv = new ImageView(ctx);
            iv.setImageResource(iconRes);
            iv.setColorFilter(CYAN);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16));
            iLp.rightMargin = dp(ctx, 8);
            hdr.addView(iv, iLp);
        }

        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextColor(SKY);
        tv.setTextSize(11.5f);
        tv.setTypeface(fontBold(ctx));
        tv.setLetterSpacing(0.08f);
        hdr.addView(tv);
        card.addView(hdr);

        parent.addView(card, lp);
        return card;
    }

    public static LinearLayout actionButton(Context ctx, int iconRes, String label, int style, View.OnClickListener onClick) {
        LinearLayout btn = new LinearLayout(ctx);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0);

        Drawable bg;
        int fg;
        if (style == BTN_PRIMARY) {
            GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{CYAN, SKY}
            );
            gd.setCornerRadius(dp(ctx, 14));
            bg = gd;
            fg = VOID;
        } else if (style == BTN_DANGER) {
            bg = cardBg(ctx, Color.parseColor("#28111D"), Color.parseColor("#4C1D30"), 14);
            fg = Color.parseColor("#FDA4AF");
        } else {
            bg = cardBg(ctx, SURFACE_ALT, Color.parseColor("#24314D"), 14);
            fg = TEXT_PRI;
        }
        btn.setBackground(ripple(ctx, bg, 14));
        btn.setClickable(true);
        btn.setFocusable(true);
        if (onClick != null) {
            btn.setOnClickListener(v -> {
                haptic(v);
                onClick.onClick(v);
            });
        }

        if (iconRes != 0) {
            ImageView iv = new ImageView(ctx);
            iv.setImageResource(iconRes);
            iv.setColorFilter(fg);
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(ctx, 17), dp(ctx, 17));
            iLp.rightMargin = dp(ctx, 8);
            btn.addView(iv, iLp);
        }

        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(12.5f);
        tv.setTypeface(fontBold(ctx));
        tv.setLetterSpacing(0.03f);
        btn.addView(tv);
        return btn;
    }

    public static final class OptionItem {
        public final String key;
        final LinearLayout root;
        final View checkCircle;
        final ImageView checkIcon;

        OptionItem(String key, LinearLayout root, View checkCircle, ImageView checkIcon) {
            this.key = key;
            this.root = root;
            this.checkCircle = checkCircle;
            this.checkIcon = checkIcon;
        }
    }

    public static final class OptionGroup {
        private final Context ctx;
        private final List<OptionItem> items = new ArrayList<>();
        private String selectedKey = "";
        private Runnable onChange;

        public OptionGroup(Context ctx) {
            this.ctx = ctx;
        }

        public void setOnChangeListener(Runnable r) {
            this.onChange = r;
        }

        public String getSelectedKey() {
            return selectedKey;
        }

        public void setSelectedKey(String key) {
            this.selectedKey = key == null ? "" : key;
            for (OptionItem it : items) {
                boolean active = it.key.equals(this.selectedKey);
                Drawable bg = cardBg(ctx, active ? SURFACE_ACTIVE : SURFACE_ALT, active ? Color.parseColor("#0EA5E9") : HAIRLINE, 14);
                it.root.setBackground(ripple(ctx, bg, 14));
                GradientDrawable cBg = new GradientDrawable();
                cBg.setShape(GradientDrawable.OVAL);
                if (active) {
                    cBg.setColor(CYAN);
                } else {
                    cBg.setColor(Color.TRANSPARENT);
                    cBg.setStroke(dp(ctx, 1), TEXT_MUTED);
                }
                it.checkCircle.setBackground(cBg);
                it.checkIcon.setVisibility(active ? View.VISIBLE : View.INVISIBLE);
            }
        }

        public void addOption(LinearLayout parent, String key, int iconRes, String title, String subtitle) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 11));
            row.setClickable(true);
            row.setFocusable(true);

            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(ctx, 8);

            if (iconRes != 0) {
                View badge = iconCircle(ctx, iconRes, SKY, Color.parseColor("#18243E"), 34);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34));
                bLp.rightMargin = dp(ctx, 12);
                row.addView(badge, bLp);
            }

            LinearLayout textCol = new LinearLayout(ctx);
            textCol.setOrientation(LinearLayout.VERTICAL);
            TextView tTv = new TextView(ctx);
            tTv.setText(title);
            tTv.setTextColor(TEXT_PRI);
            tTv.setTextSize(13.5f);
            tTv.setTypeface(fontSemiBold(ctx));
            textCol.addView(tTv);

            if (subtitle != null && !subtitle.isEmpty()) {
                TextView sTv = new TextView(ctx);
                sTv.setText(subtitle);
                sTv.setTextColor(TEXT_SEC);
                sTv.setTextSize(11.5f);
                sTv.setTypeface(fontMedium(ctx));
                textCol.addView(sTv);
            }
            row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            FrameLayout checkWrap = new FrameLayout(ctx);
            ImageView chk = new ImageView(ctx);
            chk.setImageResource(R.drawable.ic_check);
            chk.setColorFilter(VOID);
            int p = dp(ctx, 4);
            chk.setPadding(p, p, p, p);
            checkWrap.addView(chk, new FrameLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22)));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22));
            cLp.leftMargin = dp(ctx, 10);
            row.addView(checkWrap, cLp);

            OptionItem item = new OptionItem(key, row, checkWrap, chk);
            items.add(item);
            row.setOnClickListener(v -> {
                haptic(v);
                setSelectedKey(key);
                if (onChange != null) onChange.run();
            });
            parent.addView(row, rLp);
            setSelectedKey(selectedKey);
        }
    }

    public static final class ToggleRow {
        private boolean checked;
        private final FrameLayout track;
        private final View thumb;
        private final Context ctx;
        private Runnable onChange;

        public ToggleRow(Context ctx, LinearLayout parent, int iconRes, String title, String subtitle, boolean initial) {
            this.ctx = ctx;
            this.checked = initial;

            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(ripple(ctx, cardBg(ctx, SURFACE_ALT, HAIRLINE, 14), 14));
            row.setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 11));
            row.setClickable(true);
            row.setFocusable(true);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(ctx, 8);

            if (iconRes != 0) {
                View badge = iconCircle(ctx, iconRes, SKY, Color.parseColor("#18243E"), 34);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34));
                bLp.rightMargin = dp(ctx, 12);
                row.addView(badge, bLp);
            }

            LinearLayout textCol = new LinearLayout(ctx);
            textCol.setOrientation(LinearLayout.VERTICAL);
            TextView tTv = new TextView(ctx);
            tTv.setText(title);
            tTv.setTextColor(TEXT_PRI);
            tTv.setTextSize(13.5f);
            tTv.setTypeface(fontSemiBold(ctx));
            textCol.addView(tTv);

            if (subtitle != null && !subtitle.isEmpty()) {
                TextView sTv = new TextView(ctx);
                sTv.setText(subtitle);
                sTv.setTextColor(TEXT_SEC);
                sTv.setTextSize(11.5f);
                sTv.setTypeface(fontMedium(ctx));
                textCol.addView(sTv);
            }
            row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            track = new FrameLayout(ctx);
            thumb = new View(ctx);
            FrameLayout.LayoutParams thLp = new FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20));
            thLp.gravity = Gravity.CENTER_VERTICAL;
            track.addView(thumb, thLp);

            LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(dp(ctx, 46), dp(ctx, 26));
            trLp.leftMargin = dp(ctx, 10);
            row.addView(track, trLp);

            row.setOnClickListener(v -> {
                haptic(v);
                setChecked(!checked);
                if (onChange != null) onChange.run();
            });
            parent.addView(row, rLp);
            refresh();
        }

        public void setOnChangeListener(Runnable r) { this.onChange = r; }

        public boolean isChecked() { return checked; }

        public void setChecked(boolean val) {
            this.checked = val;
            refresh();
        }

        private void refresh() {
            GradientDrawable trBg = new GradientDrawable();
            trBg.setCornerRadius(dp(ctx, 13));
            trBg.setColor(checked ? CYAN : Color.parseColor("#1E293B"));
            track.setBackground(trBg);

            GradientDrawable thBg = new GradientDrawable();
            thBg.setShape(GradientDrawable.OVAL);
            thBg.setColor(checked ? VOID : TEXT_SEC);
            thumb.setBackground(thBg);

            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) thumb.getLayoutParams();
            lp.leftMargin = dp(ctx, checked ? 23 : 3);
            thumb.setLayoutParams(lp);
        }
    }

    public static Dialog showModal(
        Context ctx,
        String title,
        String subtitle,
        View contentView,
        String posLabel,
        View.OnClickListener onPos,
        String negLabel
    ) {
        Dialog dlg = new Dialog(ctx);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(cardBg(ctx, SURFACE, Color.parseColor("#24314D"), 22));
        card.setPadding(dp(ctx, 20), dp(ctx, 18), dp(ctx, 20), dp(ctx, 18));

        TextView tTv = new TextView(ctx);
        tTv.setText(title);
        tTv.setTextColor(TEXT_PRI);
        tTv.setTextSize(17f);
        tTv.setTypeface(fontBold(ctx));
        card.addView(tTv);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sTv = new TextView(ctx);
            sTv.setText(subtitle);
            sTv.setTextColor(TEXT_SEC);
            sTv.setTextSize(12f);
            sTv.setTypeface(fontMedium(ctx));
            sTv.setPadding(0, dp(ctx, 2), 0, dp(ctx, 12));
            card.addView(sTv);
        }

        if (contentView != null) {
            card.addView(contentView);
        }

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(ctx, 14);

        if (negLabel != null && !negLabel.isEmpty()) {
            LinearLayout neg = actionButton(ctx, 0, negLabel, BTN_TONAL, v -> dlg.dismiss());
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, dp(ctx, 44), 1f);
            if (posLabel != null) nLp.rightMargin = dp(ctx, 8);
            btnRow.addView(neg, nLp);
        }

        if (posLabel != null && !posLabel.isEmpty()) {
            LinearLayout pos = actionButton(ctx, 0, posLabel, BTN_PRIMARY, v -> {
                if (onPos != null) onPos.onClick(v);
                else dlg.dismiss();
            });
            btnRow.addView(pos, new LinearLayout.LayoutParams(0, dp(ctx, 44), 1f));
        }

        card.addView(btnRow, rowLp);
        card.setAlpha(0f);
        card.setScaleX(0.95f);
        card.setScaleY(0.95f);
        dlg.setContentView(card);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setLayout(dp(ctx, 336), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
        card.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180)
            .setInterpolator(new DecelerateInterpolator())
            .start();
        return dlg;
    }
}
