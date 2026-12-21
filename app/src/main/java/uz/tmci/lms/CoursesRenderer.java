package uz.tmci.lms;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CoursesRenderer {
    public interface UrlOpener { void open(String url); }
    private static final Pattern LEAD_NUM = Pattern.compile("^(\\d+)");

    private CoursesRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        Elements cards = doc.select("div[data-course-cards] article.sp-card");
        root.addView(UiKit.header(ctx, "Fanlar", cards.size() + " ta faol modul", onRefresh));

        Elements stats = doc.select("div[data-course-cards] dl > div");
        if (!stats.isEmpty()) {
            LinearLayout strip = new LinearLayout(ctx);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            int max = Math.min(3, stats.size());
            for (int i = 0; i < max; i++) {
                Element st = stats.get(i);
                String lbl = st.select("dt").text().trim();
                Matcher m = LEAD_NUM.matcher(st.select("dd").text().trim());
                String num = m.find() ? m.group(1) : "0";
                LinearLayout b = UiKit.card(ctx, 10, 14);
                b.setGravity(Gravity.CENTER);
                int col = i == 0 ? UiKit.brand(ctx) : (i == 1 ? UiKit.warnFg(ctx) : ("0".equals(num) ? UiKit.okFg(ctx) : UiKit.errFg(ctx)));
                b.addView(UiKit.text(ctx, num, 26, col, true));
                TextView l = UiKit.text(ctx, lbl, 10.5f, UiKit.muted(ctx), true);
                l.setMaxLines(1);
                l.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
                b.addView(l);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (i < max - 1) lp.rightMargin = UiKit.dp(ctx, 8);
                strip.addView(b, lp);
            }
            root.addView(strip, UiKit.vParams(UiKit.dp(ctx, 14)));
        }

        for (Element art : cards) {
            Element link = art.selectFirst("h2 a");
            String title = link != null ? link.text().trim() : art.select("h2").text().trim();
            String courseUrl = link != null ? link.absUrl("href") : "https://lms.tmci.uz/student/my-courses";
            Element attLink = art.selectFirst("a[title=Davomat]");
            String attUrl = attLink != null ? attLink.absUrl("href") : courseUrl;
            String missed = attLink != null ? attLink.select("span.font-semibold").text().trim() : "";
            String progText = art.select("div.mb-1\\.5 span.font-bold").text().trim();
            int pct = UiKit.parsePercent(progText);
            int accent = pct >= 80 ? UiKit.okFg(ctx) : (pct >= 65 ? UiKit.brand(ctx) : UiKit.warnFg(ctx));

            LinearLayout c = UiKit.card(ctx, 16, 16);
            c.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.surface(ctx), UiKit.line(ctx), 1, 22)));
            c.setOnClickListener(v -> opener.open(courseUrl));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            LinearLayout left = new LinearLayout(ctx);
            left.setOrientation(LinearLayout.VERTICAL);
            TextView tvT = UiKit.text(ctx, title, 15.5f, UiKit.ink(ctx), true);
            tvT.setMaxLines(2);
            left.addView(tvT);
            String sub = missed.isEmpty() ? "Faol modul" : missed + " ta qoldirilgan dars";
            TextView tvS = UiKit.text(ctx, sub, 12, UiKit.muted(ctx), false);
            tvS.setPadding(0, UiKit.dp(ctx, 3), 0, 0);
            left.addView(tvS);
            top.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView bigPct = UiKit.text(ctx, progText.isEmpty() ? "—" : progText, 22, accent, true);
            bigPct.setPadding(UiKit.dp(ctx, 10), 0, 0, 0);
            top.addView(bigPct);
            c.addView(top);

            View pb = UiKit.progressBar(ctx, pct, accent);
            LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 6));
            pblp.topMargin = UiKit.dp(ctx, 12);
            c.addView(pb, pblp);

            LinearLayout actions = new LinearLayout(ctx);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, UiKit.dp(ctx, 12), 0, 0);

            TextView b1 = UiKit.text(ctx, "Davomat", 12, UiKit.brand(ctx), true);
            b1.setGravity(Gravity.CENTER);
            b1.setPadding(0, UiKit.dp(ctx, 9), 0, UiKit.dp(ctx, 9));
            b1.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.brandSoft(ctx), 0, 0, 12)));
            b1.setOnClickListener(v -> opener.open(attUrl));
            LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp1.rightMargin = UiKit.dp(ctx, 8);
            actions.addView(b1, lp1);

            TextView b2 = UiKit.text(ctx, "Kalendar", 12, UiKit.ink(ctx), true);
            b2.setGravity(Gravity.CENTER);
            b2.setPadding(0, UiKit.dp(ctx, 9), 0, UiKit.dp(ctx, 9));
            b2.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.surface2(ctx), UiKit.line(ctx), 1, 12)));
            b2.setOnClickListener(v -> opener.open(courseUrl));
            actions.addView(b2, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            c.addView(actions);
            root.addView(c, UiKit.vParams(UiKit.dp(ctx, 12)));
        }
    }
}