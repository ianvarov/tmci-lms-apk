package uz.tmci.lms;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

public class InfoRenderer {

    public interface UrlOpener {
        void open(String url);
    }

    public static void render(
            Context ctx,
            LinearLayout container,
            String html,
            boolean dark,
            UrlOpener opener,
            Runnable onRefresh
    ) {
        container.removeAllViews();
        int colorCard = dark ? Color.parseColor("#141827") : Color.WHITE;
        int colorBorder = dark ? Color.parseColor("#24293D") : Color.parseColor("#E2E8F0");
        int colorText = dark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
        int colorMuted = dark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");
        int colorSubtle = dark ? Color.parseColor("#1C2135") : Color.parseColor("#F1F5F9");
        int colorBrand = dark ? Color.parseColor("#FB7185") : Color.parseColor("#881337");

        // Header
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(ctx, 2), dp(ctx, 6), dp(ctx, 2), dp(ctx, 14));

        TextView title = new TextView(ctx);
        title.setText("Ma'lumot");
        title.setTextColor(colorText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView refresh = new TextView(ctx);
        refresh.setText("↻");
        refresh.setTextColor(colorText);
        refresh.setTextSize(20);
        refresh.setGravity(Gravity.CENTER);
        GradientDrawable rBg = new GradientDrawable();
        rBg.setShape(GradientDrawable.OVAL);
        rBg.setColor(colorCard);
        rBg.setStroke(dp(ctx, 1), colorBorder);
        refresh.setBackground(rBg);
        refresh.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            onRefresh.run();
        });
        header.addView(refresh, new LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)));
        container.addView(header);

        Document doc = Jsoup.parse(html);
        Elements cards = doc.select("main#sp-main section.sp-card");

        for (Element sec : cards) {
            Element h2 = sec.selectFirst("h2");
            String secTitle = h2 != null ? h2.text().trim() : "";

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 14));
            GradientDrawable cBg = new GradientDrawable();
            cBg.setColor(colorCard);
            cBg.setCornerRadius(dp(ctx, 20));
            cBg.setStroke(dp(ctx, 1), colorBorder);
            card.setBackground(cBg);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cLp.bottomMargin = dp(ctx, 12);

            if (!secTitle.isEmpty()) {
                TextView t = new TextView(ctx);
                t.setText(secTitle);
                t.setTextColor(colorText);
                t.setTextSize(16);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setPadding(0, 0, 0, dp(ctx, 10));
                card.addView(t);
            }

            Elements dlRows = sec.select("dl > div");
            for (Element dr : dlRows) {
                Element dt = dr.selectFirst("dt");
                Element dd = dr.selectFirst("dd");
                if (dt == null || dd == null) continue;

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(colorSubtle);
                bg.setCornerRadius(dp(ctx, 12));
                row.setBackground(bg);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                rLp.bottomMargin = dp(ctx, 6);

                TextView k = new TextView(ctx);
                k.setText(dt.text().trim());
                k.setTextColor(colorMuted);
                k.setTextSize(12.5f);

                TextView v = new TextView(ctx);
                v.setText(dd.text().trim());
                v.setTextColor(colorText);
                v.setTextSize(13);
                v.setTypeface(Typeface.DEFAULT_BOLD);
                v.setGravity(Gravity.END);

                row.addView(k, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(row, rLp);
            }

            Element histLink = sec.selectFirst("a[href*=payment-history]");
            if (histLink != null) {
                String href = histLink.attr("href");
                TextView btn = new TextView(ctx);
                btn.setText("To'lovlar tarixi ›");
                btn.setTextColor(Color.WHITE);
                btn.setTextSize(14);
                btn.setTypeface(Typeface.DEFAULT_BOLD);
                btn.setGravity(Gravity.CENTER);
                btn.setPadding(dp(ctx, 16), dp(ctx, 11), dp(ctx, 16), dp(ctx, 11));
                GradientDrawable btnBg = new GradientDrawable();
                btnBg.setColor(Color.parseColor("#881337"));
                btnBg.setCornerRadius(dp(ctx, 14));
                btn.setBackground(btnBg);
                btn.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    opener.open(href);
                });
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                bLp.topMargin = dp(ctx, 6);
                card.addView(btn, bLp);
            }

            container.addView(card, cLp);
        }
    }

    private static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }
}