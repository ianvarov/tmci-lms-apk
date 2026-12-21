package uz.tmci.lms;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class UiKit {
    private UiKit() {}

    public static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public static int bg(Context c)        { return Color.parseColor("#09090D"); }
    public static int surface(Context c)   { return Color.parseColor("#13131C"); }
    public static int surface2(Context c)  { return Color.parseColor("#1B1B28"); }
    public static int dockBg(Context c)    { return Color.parseColor("#F014141E"); }
    public static int ink(Context c)       { return Color.parseColor("#F8FAFC"); }
    public static int muted(Context c)     { return Color.parseColor("#8B90A5"); }
    public static int line(Context c)      { return Color.parseColor("#252536"); }
    public static int brand(Context c)     { return Color.parseColor("#F43F5E"); }
    public static int brandDeep(Context c) { return Color.parseColor("#9F1239"); }
    public static int brandSoft(Context c) { return Color.parseColor("#2B111C"); }
    public static int okFg(Context c)      { return Color.parseColor("#34D399"); }
    public static int okBg(Context c)      { return Color.parseColor("#0B2A20"); }
    public static int warnFg(Context c)    { return Color.parseColor("#FBBF24"); }
    public static int warnBg(Context c)    { return Color.parseColor("#2A2008"); }
    public static int errFg(Context c)     { return Color.parseColor("#FB7185"); }
    public static int errBg(Context c)     { return Color.parseColor("#2D1119"); }
    public static int infoFg(Context c)    { return Color.parseColor("#60A5FA"); }
    public static int infoBg(Context c)    { return Color.parseColor("#10213B"); }

    public static ImageView icon(Context ctx, int resId, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tintColor);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp)));
        return iv;
    }

    public static GradientDrawable round(Context ctx, int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0) d.setStroke(dp(ctx, strokeDp), stroke);
        return d;
    }

    public static GradientDrawable spotlightBg(Context ctx, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor("#9F1239"),
                           Color.parseColor("#4C0519"),
                           Color.parseColor("#180A12") });
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(dp(ctx, 1), Color.parseColor("#33FB7185"));
        return d;
    }

    public static GradientDrawable idCardBg(Context ctx, int radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor("#1F1F2E"),
                           Color.parseColor("#141420"),
                           Color.parseColor("#2B0E1A") });
        d.setCornerRadius(dp(ctx, radiusDp));
        d.setStroke(dp(ctx, 1), Color.parseColor("#36364F"));
        return d;
    }

    public static RippleDrawable ripple(Context ctx, GradientDrawable content) {
        return new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#28FFFFFF")), content, null);
    }

    public static LinearLayout card(Context ctx, int padH, int padV) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(ctx, surface(ctx), line(ctx), 1, 22));
        c.setPadding(dp(ctx, padH), dp(ctx, padV), dp(ctx, padH), dp(ctx, padV));
        return c;
    }

    public static LinearLayout.LayoutParams vParams(int mbPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = mbPx;
        return lp;
    }

    public static TextView text(Context ctx, String val, float sp, int color, boolean bold) {
        TextView tv = new TextView(ctx);
        tv.setText(val);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return tv;
    }

    public static TextView badge(Context ctx, String label, int fg, int bg) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(10.5f);
        tv.setTextColor(fg);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4));
        tv.setBackground(round(ctx, bg, 0, 0, 99));
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(line(ctx));
        v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 1)));
        return v;
    }

    public static View progressBar(Context ctx, int pct, int color) {
        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(round(ctx, Color.parseColor("#232334"), 0, 0, 99));
        int p = Math.max(0, Math.min(100, pct));
        View fill = new View(ctx);
        fill.setBackground(round(ctx, color, 0, 0, 99));
        track.addView(fill, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, p));
        if (p < 100) {
            track.addView(new View(ctx), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 100 - p));
        }
        return track;
    }

    public static LinearLayout header(Context ctx, String title, String subtitle, Runnable onRefresh) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(ctx, 2), dp(ctx, 8), dp(ctx, 2), dp(ctx, 16));

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView t = text(ctx, title, 26, ink(ctx), true);
        t.setLetterSpacing(-0.025f);
        left.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = text(ctx, subtitle, 12.5f, muted(ctx), false);
            s.setPadding(0, dp(ctx, 2), 0, 0);
            left.addView(s);
        }
        row.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (onRefresh != null) {
            FrameLayout btn = new FrameLayout(ctx);
            btn.setBackground(ripple(ctx, round(ctx, surface(ctx), line(ctx), 1, 99)));
            btn.setOnClickListener(v -> onRefresh.run());
            ImageView iv = icon(ctx, R.drawable.ic_refresh, 19, ink(ctx));
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(ctx, 19), dp(ctx, 19), Gravity.CENTER);
            btn.addView(iv, ilp);
            row.addView(btn, new LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)));
        }
        return row;
    }

    public static TextView primaryButton(Context ctx, String label, Runnable onClick) {
        TextView b = text(ctx, label, 14, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(ctx, 18), dp(ctx, 15), dp(ctx, 18), dp(ctx, 15));
        b.setBackground(ripple(ctx, spotlightBg(ctx, 16)));
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    public static LinearLayout emptyState(Context ctx, String title, String desc, String action, Runnable onAction) {
        LinearLayout box = card(ctx, 20, 28);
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
        if (action != null && onAction != null) {
            TextView b = primaryButton(ctx, action, onAction);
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