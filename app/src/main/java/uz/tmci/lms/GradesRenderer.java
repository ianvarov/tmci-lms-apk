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

public class GradesRenderer {

    public static void render(
            Context ctx,
            LinearLayout container,
            String html,
            boolean dark,
            Runnable onRefresh
    ) {
        container.removeAllViews();
        int colorCard = dark ? Color.parseColor("#141827") : Color.WHITE;
        int colorBorder = dark ? Color.parseColor("#24293D") : Color.parseColor("#E2E8F0");
        int colorText = dark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
        int colorMuted = dark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");
        int colorSubtle = dark ? Color.parseColor("#1C2135") : Color.parseColor("#F1F5F9");

        // Header
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(ctx, 2), dp(ctx, 6), dp(ctx, 2), dp(ctx, 14));

        TextView title = new TextView(ctx);
        title.setText("Mening baholarim");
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
        Elements sections = doc.select("section.sp-card");
        for (Element sec : sections) {
            Element h2 = sec.selectFirst("h2");
            String year = h2 != null ? h2.text().trim() : "";

            LinearLayout yearCard = new LinearLayout(ctx);
            yearCard.setOrientation(LinearLayout.VERTICAL);
            yearCard.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 12));
            GradientDrawable cBg = new GradientDrawable();
            cBg.setColor(colorCard);
            cBg.setCornerRadius(dp(ctx, 20));
            cBg.setStroke(dp(ctx, 1), colorBorder);
            yearCard.setBackground(cBg);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cLp.bottomMargin = dp(ctx, 14);

            TextView yearTv = new TextView(ctx);
            yearTv.setText(year);
            yearTv.setTextColor(colorText);
            yearTv.setTextSize(17);
            yearTv.setTypeface(Typeface.DEFAULT_BOLD);
            yearTv.setPadding(0, 0, 0, dp(ctx, 8));
            yearCard.addView(yearTv);

            Elements tbodies = sec.select("tbody");
            for (Element tb : tbodies) {
                Elements rows = tb.select("tr");
                for (Element tr : rows) {
                    Element colspan = tr.selectFirst("td[colspan]");
                    if (colspan != null) {
                        TextView semTv = new TextView(ctx);
                        semTv.setText(colspan.text().trim().toUpperCase());
                        semTv.setTextColor(colorMuted);
                        semTv.setTextSize(11);
                        semTv.setTypeface(Typeface.DEFAULT_BOLD);
                        semTv.setPadding(0, dp(ctx, 8), 0, dp(ctx, 6));
                        yearCard.addView(semTv);
                        continue;
                    }

                    Elements tds = tr.select("td");
                    if (tds.size() < 5) continue;
                    String subj = tds.get(0).text().trim();
                    String total = tds.get(3).text().trim();
                    String grade = tds.get(4).text().trim();

                    StringBuilder detail = new StringBuilder();
                    for (Element lbl : tds.get(1).select("div.table-label")) {
                        String clean = lbl.text().replaceAll("\\s+", " ").trim();
                        if (detail.length() > 0) detail.append("  ·  ");
                        detail.append(clean);
                    }

                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 11));
                    GradientDrawable rowBg = new GradientDrawable();
                    rowBg.setColor(colorSubtle);
                    rowBg.setCornerRadius(dp(ctx, 14));
                    row.setBackground(rowBg);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );
                    rLp.bottomMargin = dp(ctx, 8);

                    LinearLayout left = new LinearLayout(ctx);
                    left.setOrientation(LinearLayout.VERTICAL);

                    TextView sTv = new TextView(ctx);
                    sTv.setText(subj);
                    sTv.setTextColor(colorText);
                    sTv.setTextSize(14);
                    sTv.setTypeface(Typeface.DEFAULT_BOLD);
                    left.addView(sTv);

                    if (detail.length() > 0) {
                        TextView dTv = new TextView(ctx);
                        dTv.setText(detail.toString());
                        dTv.setTextColor(colorMuted);
                        dTv.setTextSize(11.5f);
                        dTv.setPadding(0, dp(ctx, 3), 0, 0);
                        left.addView(dTv);
                    }
                    row.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                    // Total + Grade badge
                    LinearLayout right = new LinearLayout(ctx);
                    right.setOrientation(LinearLayout.VERTICAL);
                    right.setGravity(Gravity.CENTER_HORIZONTAL);
                    right.setPadding(dp(ctx, 10), 0, 0, 0);

                    TextView badge = new TextView(ctx);
                    badge.setText(grade);
                    badge.setTextSize(14);
                    badge.setTypeface(Typeface.DEFAULT_BOLD);
                    badge.setGravity(Gravity.CENTER);
                    int bColor;
                    if ("5".equals(grade)) bColor = Color.parseColor("#16A34A");
                    else if ("4".equals(grade)) bColor = Color.parseColor("#2563EB");
                    else if ("3".equals(grade)) bColor = Color.parseColor("#D97706");
                    else bColor = Color.parseColor("#DC2626");

                    GradientDrawable bBg = new GradientDrawable();
                    bBg.setColor(Color.argb(38, Color.red(bColor), Color.green(bColor), Color.blue(bColor)));
                    bBg.setCornerRadius(dp(ctx, 10));
                    badge.setBackground(bBg);
                    badge.setTextColor(bColor);
                    right.addView(badge, new LinearLayout.LayoutParams(dp(ctx, 38), dp(ctx, 30)));

                    TextView tTv = new TextView(ctx);
                    tTv.setText(total + " ball");
                    tTv.setTextColor(colorMuted);
                    tTv.setTextSize(10.5f);
                    tTv.setPadding(0, dp(ctx, 2), 0, 0);
                    right.addView(tTv);

                    row.addView(right);
                    yearCard.addView(row, rLp);
                }
            }
            container.addView(yearCard, cLp);
        }
    }

    private static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }
}