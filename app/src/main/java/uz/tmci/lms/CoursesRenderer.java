package uz.tmci.lms;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

public class CoursesRenderer {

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
        Document doc = Jsoup.parse(html);
        container.removeAllViews();

        int colorCard = dark ? Color.parseColor("#141827") : Color.WHITE;
        int colorBorder = dark ? Color.parseColor("#24293D") : Color.parseColor("#E2E8F0");
        int colorText = dark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
        int colorMuted = dark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");
        int colorSubtle = dark ? Color.parseColor("#1C2135") : Color.parseColor("#F1F5F9");
        int colorBrand = dark ? Color.parseColor("#FB7185") : Color.parseColor("#881337");
        int colorAccent = Color.parseColor("#9F1239");

        // Header
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(ctx, 2), dp(ctx, 6), dp(ctx, 2), dp(ctx, 14));

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("Mening fanlarim");
        title.setTextColor(colorText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(title);

        Element semOpt = doc.selectFirst("select[data-semester-select] option");
        if (semOpt != null) {
            TextView sub = new TextView(ctx);
            sub.setText(semOpt.text());
            sub.setTextColor(colorMuted);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            sub.setPadding(0, dp(ctx, 2), 0, 0);
            left.addView(sub);
        }
        header.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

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

        // 3-column summary stats
        Elements statItems = doc.select("div[data-course-cards] dl > div");
        if (statItems.size() > 0) {
            LinearLayout statsRow = new LinearLayout(ctx);
            statsRow.setOrientation(LinearLayout.HORIZONTAL);
            statsRow.setPadding(dp(ctx, 8), dp(ctx, 12), dp(ctx, 8), dp(ctx, 12));
            GradientDrawable sBg = new GradientDrawable();
            sBg.setColor(colorCard);
            sBg.setCornerRadius(dp(ctx, 18));
            sBg.setStroke(dp(ctx, 1), colorBorder);
            statsRow.setBackground(sBg);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            sLp.bottomMargin = dp(ctx, 14);

            for (int i = 0; i < Math.min(statItems.size(), 3); i++) {
                Element st = statItems.get(i);
                Element dt = st.selectFirst("dt");
                Element dd = st.selectFirst("dd");

                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER);
                col.setPadding(dp(ctx, 4), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));

                TextView val = new TextView(ctx);
                val.setText(dd != null ? dd.text().trim() : "0");
                val.setTextColor(colorText);
                val.setTextSize(22);
                val.setTypeface(Typeface.DEFAULT_BOLD);

                TextView lbl = new TextView(ctx);
                String raw = dt != null ? dt.text().trim() : "";
                if (raw.contains("Qoldirilgan")) raw = "Qoldirilgan";
                if (raw.contains("Xavf")) raw = "Xavf ostida";
                lbl.setText(raw);
                lbl.setTextColor(colorMuted);
                lbl.setTextSize(11.5f);

                col.addView(val);
                col.addView(lbl);
                statsRow.addView(col, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            container.addView(statsRow, sLp);
        }

        // Course Cards
        Elements articles = doc.select("div[data-course-cards] article.sp-card");
        for (Element art : articles) {
            Element statusEl = art.selectFirst("p.flex.items-center");
            Element titleLink = art.selectFirst("h2 a");
            Element pctEl = art.selectFirst("div.mb-1\\.5 span.font-bold");
            Element attLink = art.selectFirst("a[title=Davomat]");
            Element missedVal = attLink != null ? attLink.selectFirst("span.font-semibold") : null;

            String courseName = titleLink != null ? titleLink.text().trim() : "";
            String courseUrl = titleLink != null ? titleLink.absUrl("href") : "";
            if (courseUrl.isEmpty() && titleLink != null) courseUrl = titleLink.attr("href");
            String status = statusEl != null ? statusEl.text().trim() : "";
            int pct = parseInt(pctEl != null ? pctEl.text().replaceAll("[^0-9]", "") : "0", 0);
            String missed = missedVal != null ? missedVal.text().trim() : "0";
            String attUrl = attLink != null ? attLink.attr("href") : "";

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(ctx, 16), dp(ctx, 15), dp(ctx, 16), dp(ctx, 15));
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

            if (!courseUrl.isEmpty()) {
                final String target = courseUrl;
                card.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    opener.open(target);
                });
            }

            if (!status.isEmpty()) {
                TextView stTv = new TextView(ctx);
                stTv.setText("● " + status);
                stTv.setTextColor(Color.parseColor("#16A34A"));
                stTv.setTextSize(12);
                stTv.setTypeface(Typeface.DEFAULT_BOLD);
                card.addView(stTv);
            }

            TextView nameTv = new TextView(ctx);
            nameTv.setText(courseName);
            nameTv.setTextColor(colorText);
            nameTv.setTextSize(16.5f);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setPadding(0, dp(ctx, 4), 0, dp(ctx, 10));
            card.addView(nameTv);

            LinearLayout progHeader = new LinearLayout(ctx);
            progHeader.setOrientation(LinearLayout.HORIZONTAL);
            TextView pLbl = new TextView(ctx);
            pLbl.setText("Kurs bo'yicha o'zlashtirish");
            pLbl.setTextColor(colorMuted);
            pLbl.setTextSize(12);
            TextView pVal = new TextView(ctx);
            pVal.setText(pct + "%");
            pVal.setTextColor(colorBrand);
            pVal.setTextSize(12.5f);
            pVal.setTypeface(Typeface.DEFAULT_BOLD);
            progHeader.addView(pLbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            progHeader.addView(pVal);
            card.addView(progHeader);

            ProgressBar pb = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(100);
            pb.setProgress(pct);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                pb.setProgressTintList(android.content.res.ColorStateList.valueOf(colorAccent));
            }
            LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(ctx, 6)
            );
            pbLp.topMargin = dp(ctx, 5);
            pbLp.bottomMargin = dp(ctx, 12);
            card.addView(pb, pbLp);

            LinearLayout bottomRow = new LinearLayout(ctx);
            bottomRow.setOrientation(LinearLayout.HORIZONTAL);
            bottomRow.setGravity(Gravity.CENTER_VERTICAL);
            bottomRow.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
            GradientDrawable bBg = new GradientDrawable();
            bBg.setColor(colorSubtle);
            bBg.setCornerRadius(dp(ctx, 12));
            bottomRow.setBackground(bBg);

            TextView mLbl = new TextView(ctx);
            mLbl.setText("Qoldirilgan darslar: " + missed);
            mLbl.setTextColor(colorText);
            mLbl.setTextSize(13);
            mLbl.setTypeface(Typeface.DEFAULT_BOLD);

            TextView attBtn = new TextView(ctx);
            attBtn.setText("Davomat ›");
            attBtn.setTextColor(colorBrand);
            attBtn.setTextSize(13);
            attBtn.setTypeface(Typeface.DEFAULT_BOLD);

            bottomRow.addView(mLbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            bottomRow.addView(attBtn);

            if (!attUrl.isEmpty()) {
                final String targetAtt = attUrl;
                bottomRow.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    opener.open(targetAtt);
                });
            }

            card.addView(bottomRow);
            container.addView(card, cLp);
        }
    }

    private static int parseInt(String s, int fb) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fb; }
    }

    private static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }
}