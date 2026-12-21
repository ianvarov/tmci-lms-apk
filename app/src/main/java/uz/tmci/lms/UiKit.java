package uz.tmci.lms;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class UiKit {
    private UiKit() {}

    public static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }

    public static boolean isDark(Context ctx) {
        int mask = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int bg(Context ctx)        { return Color.parseColor(isDark(ctx) ? "#0B0B10" : "#F3F4F7"); }
    public static int surface(Context ctx)   { return Color.parseColor(isDark(ctx) ? "#16161F" : "#FFFFFF"); }
    public static int surface2(Context ctx)  { return Color.parseColor(isDark(ctx) ? "#1E1E2A" : "#F8FAFC"); }
    public static int ink(Context ctx)       { return Color.parseColor(isDark(ctx) ? "#F4F4F7" : "#0F172A"); }
    public static int muted(Context ctx)     { return Color.parseColor(isDark(ctx) ? "#9CA3AF" : "#64748B"); }
    public static int line(Context ctx)      { return Color.parseColor(isDark(ctx) ? "#292937" : "#E5E7EF"); }
    public static int brand(Context ctx)     { return Color.parseColor(isDark(ctx) ? "#E11D48" : "#881337"); }
    public static int brand2(Context ctx)    { return Color.parseColor(isDark(ctx) ? "#FB7185" : "#9F1239"); }
    public static int brandSoft(Context ctx) { return Color.parseColor(isDark(ctx) ? "#2E1019" : "#FBECEF"); }
    public static int okFg(Context ctx)      { return Color.parseColor(isDark(ctx) ? "#34D399" : "#047857"); }
    public static int okBg(Context ctx)      { return Color.parseColor(isDark(ctx) ? "#0B2920" : "#ECFDF5"); }
    public static int warnFg(Context ctx)    { return Color.parseColor(isDark(ctx) ? "#FBBF24" : "#B45309"); }
    public static int warnBg(Context ctx)    { return Color.parseColor(isDark(ctx) ? "#2A1F08" : "#FFFBEB"); }
    public static int errFg(Context ctx)     { return Color.parseColor(isDark(ctx) ? "#F87171" : "#B91C1C"); }
    public static int errBg(Context ctx)     { return Color.parseColor(isDark(ctx) ? "#2E1215" : "#FEF2F2"); }
    public static int infoFg(Context ctx)    { return Color.parseColor(isDark(ctx) ? "#60A5FA" : "#1D4ED8"); }
    public static int infoBg(Context ctx)    { return Color.parseColor(isDark(ctx) ? "#10203B" : "#EFF6FF"); }

    public static GradientDrawable round(Context ctx, int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0) d.setStroke(dp(ctx, strokeDp), strokeColor);
        return d;
    }

    public static GradientDrawable heroBg(Context ctx, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor(isDark(ctx) ? "#6F0E2B" : "#9F1239"),
                           Color.parseColor(isDark(ctx) ? "#3D0718" : "#881337"),
                           Color.parseColor(isDark(ctx) ? "#1E050D" : "#5F0B26") });
        d.setCornerRadius(dp(ctx, radiusDp));
        return d;
    }

    public static RippleDrawable ripple(Context ctx, GradientDrawable content) {
        int rColor = isDark(ctx) ? Color.parseColor("#33FFFFFF") : Color.parseColor("#18881337");
        return new RippleDrawable(ColorStateList.valueOf(rColor), content, null);
    }

    public static LinearLayout card(Context ctx, int padH, int padV) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(ctx, surface(ctx), line(ctx), 1, 20));
        c.setElevation(dp(ctx, isDark(ctx) ? 1 : 2));
        c.setPadding(dp(ctx, padH), dp(ctx, padV), dp(ctx, padH), dp(ctx, padV));
        return c;
    }

    public static LinearLayout.LayoutParams vParams(int marginBottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = marginBottomDp;
        return lp;
    }

    public static TextView badge(Context ctx, String text, int fg, int bg) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(11);
        tv.setTextColor(fg);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        tv.setBackground(round(ctx, bg, 0, 0, 99));
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    public static TextView text(Context ctx, String value, float sp, int color, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(value);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        else tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        return tv;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(line(ctx));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 1));
        v.setLayoutParams(lp);
        return v;
    }

    public static View progressBar(Context ctx, int percent, int fillColor) {
        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(round(ctx, isDark(ctx) ? Color.parseColor("#2A2A38") : Color.parseColor("#E9ECF2"), 0, 0, 99));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 8));
        track.setLayoutParams(tlp);

        int p = Math.max(0, Math.min(100, percent));
        View fill = new View(ctx);
        fill.setBackground(round(ctx, fillColor, 0, 0, 99));
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, p);
        track.addView(fill, flp);
        if (p < 100) {
            View empty = new View(ctx);
            track.addView(empty, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 100 - p));
        }
        return track;
    }

    public static LinearLayout header(Context ctx, String title, String subtitle, Runnable onRefresh) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(ctx, 2), dp(ctx, 6), dp(ctx, 2), dp(ctx, 16));

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(ctx, title, 25, ink(ctx), true);
        t.setLetterSpacing(-0.02f);
        left.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = text(ctx, subtitle, 13, muted(ctx), false);
            s.setPadding(0, dp(ctx, 2), 0, 0);
            left.addView(s);
        }
        row.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (onRefresh != null) {
            TextView btn = new TextView(ctx);
            btn.setText("↻");
            btn.setTextSize(19);
            btn.setTextColor(brand(ctx));
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setBackground(ripple(ctx, round(ctx, surface(ctx), line(ctx), 1, 99)));
            btn.setElevation(dp(ctx, 2));
            btn.setOnClickListener(v -> onRefresh.run());
            row.addView(btn, new LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)));
        }
        return row;
    }

    public static TextView primaryButton(Context ctx, String label, Runnable onClick) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextSize(14);
        btn.setTextColor(Color.WHITE);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 14));
        btn.setBackground(ripple(ctx, heroBg(ctx, 14)));
        btn.setElevation(dp(ctx, 3));
        btn.setOnClickListener(v -> onClick.run());
        return btn;
    }

    public static LinearLayout emptyState(Context ctx, String title, String desc, String actionText, Runnable onAction) {
        LinearLayout box = card(ctx, 20, 26);
        box.setGravity(Gravity.CENTER);
        TextView t = text(ctx, title, 16, ink(ctx), true);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        if (desc != null && !desc.isEmpty()) {
            TextView d = text(ctx, desc, 13, muted(ctx), false);
            d.setGravity(Gravity.CENTER);
            d.setPadding(0, dp(ctx, 6), 0, 0);
            box.addView(d);
        }
        if (actionText != null && onAction != null) {
            TextView b = primaryButton(ctx, actionText, onAction);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(ctx, 16);
            box.addView(b, lp);
        }
        return box;
    }

    public static int parsePercent(String raw) {
        if (raw == null) return 0;
        String num = raw.replaceAll("[^0-9]", "");
        if (num.isEmpty()) return 0;
        try { return Math.max(0, Math.min(100, Integer.parseInt(num))); }
        catch (Exception e) { return 0; }
    }
}