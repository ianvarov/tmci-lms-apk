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
    private static final Pattern LEAD_NUM = Pattern.compile("^(\\d+)\\s*(.*)$");

    private CoursesRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        Elements cards = doc.select("div[data-course-cards] article.sp-card");
        String subtitle = cards.isEmpty() ? "Joriy semestr fanlari" : cards.size() + " ta faol modul";
        root.addView(UiKit.header(ctx, "Mening fanlarim", subtitle, onRefresh));

        Elements stats = doc.select("div[data-course-cards] dl > div");
        if (!stats.isEmpty()) {
            LinearLayout strip = new LinearLayout(ctx);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            int max = Math.min(3, stats.size());
            for (int i = 0; i < max; i++) {
                Element st = stats.get(i);
                String lbl = st.select("dt").text().trim();
                String rawVal = st.select("dd").text().trim();
                Matcher m = LEAD_NUM.matcher(rawVal);
                String num = m.matches() ? m.group(1) : rawVal;

                LinearLayout box = UiKit.card(ctx, 10, 14);
                box.setGravity(Gravity.CENTER);
                int numColor = (i == 2 && !"0".equals(num)) ? UiKit.errFg(ctx)
                             : (i == 1 ? UiKit.warnFg(ctx) : UiKit.brand(ctx));
                TextView numTv = UiKit.text(ctx, num.isEmpty() ? "0" : num, 24, numColor, true);
                numTv.setGravity(Gravity.CENTER);
                box.addView(numTv);

                TextView lTv = UiKit.text(ctx, lbl, 11, UiKit.muted(ctx), true);
                lTv.setGravity(Gravity.CENTER);
                lTv.setMaxLines(1);
                lTv.setPadding(0, UiKit.dp(ctx, 3), 0, 0);
                box.addView(lTv);

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (i < max - 1) lp.rightMargin = UiKit.dp(ctx, 8);
                strip.addView(box, lp);
            }
            root.addView(strip, UiKit.vParams(UiKit.dp(ctx, 14)));
        }

        if (cards.isEmpty()) {
            root.addView(UiKit.emptyState(ctx, "Fanlar topilmadi", "Yangilab ko'ring yoki portaldan oching.",
                    "Portalda ochish", () -> opener.open("https://lms.tmci.uz/student/my-courses")));
            return;
        }

        for (Element art : cards) {
            Element link = art.selectFirst("h2 a");
            String title = link != null ? link.text().trim() : art.select("h2").text().trim();
            String courseUrl = link != null ? link.absUrl("href") : "https://lms.tmci.uz/student/my-courses";
            Element attLink = art.selectFirst("a[title=Davomat]");
            String attUrl = attLink != null ? attLink.absUrl("href") : courseUrl;
            String missedVal = attLink != null ? attLink.select("span.font-semibold").text().trim() : "";
            String progText = art.select("div.mb-1\\.5 span.font-bold").text().trim();
            if (progText.isEmpty()) progText = missedVal;
            int pct = UiKit.parsePercent(progText);

            LinearLayout c = UiKit.card(ctx, 16, 15);
            c.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.surface(ctx), UiKit.line(ctx), 1, 20)));
            c.setOnClickListener(v -> opener.open(courseUrl));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            int accent = pct >= 80 ? UiKit.okFg(ctx) : (pct >= 65 ? UiKit.brand(ctx) : UiKit.errFg(ctx));
            int accentBg = pct >= 80 ? UiKit.okBg(ctx) : (pct >= 65 ? UiKit.brandSoft(ctx) : UiKit.errBg(ctx));

            View stripe = new View(ctx);
            stripe.setBackground(UiKit.round(ctx, accent, 0, 0, 99));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 4), UiKit.dp(ctx, 36));
            slp.rightMargin = UiKit.dp(ctx, 12);
            top.addView(stripe, slp);

            LinearLayout info = new LinearLayout(ctx);
            info.setOrientation(LinearLayout.VERTICAL);
            TextView tvTitle = UiKit.text(ctx, title, 15, UiKit.ink(ctx), true);
            tvTitle.setMaxLines(2);
            info.addView(tvTitle);

            for (Element m : art.select("p.flex.items-center")) {
                String mt = m.text().trim();
                if (!mt.isEmpty() && !mt.equals(title)) {
                    TextView mv = UiKit.text(ctx, mt, 12, UiKit.muted(ctx), false);
                    mv.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
                    mv.setMaxLines(1);
                    info.addView(mv);
                    break;
                }
            }
            top.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            if (!progText.isEmpty()) {
                top.addView(UiKit.badge(ctx, progText, accent, accentBg));
            }
            c.addView(top);

            if (!progText.isEmpty()) {
                View pb = UiKit.progressBar(ctx, pct, accent);
                LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(ctx, 7));
                pblp.topMargin = UiKit.dp(ctx, 12);
                c.addView(pb, pblp);
            }

            LinearLayout actions = new LinearLayout(ctx);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, UiKit.dp(ctx, 12), 0, 0);

            String attLabel = missedVal.isEmpty() ? "Davomat" : "Davomat (" + missedVal + " qoldi)";
            TextView btnAtt = UiKit.text(ctx, attLabel, 12, UiKit.brand(ctx), true);
            btnAtt.setGravity(Gravity.CENTER);
            btnAtt.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 9), UiKit.dp(ctx, 10), UiKit.dp(ctx, 9));
            btnAtt.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.brandSoft(ctx), 0, 0, 12)));
            btnAtt.setOnClickListener(v -> opener.open(attUrl));
            LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            b1.rightMargin = UiKit.dp(ctx, 8);
            actions.addView(btnAtt, b1);

            TextView btnCal = UiKit.text(ctx, "Kalendar", 12, UiKit.ink(ctx), true);
            btnCal.setGravity(Gravity.CENTER);
            btnCal.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 9), UiKit.dp(ctx, 10), UiKit.dp(ctx, 9));
            btnCal.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.surface2(ctx), UiKit.line(ctx), 1, 12)));
            btnCal.setOnClickListener(v -> opener.open(courseUrl));
            actions.addView(btnCal, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            c.addView(actions);
            root.addView(c, UiKit.vParams(UiKit.dp(ctx, 12)));
        }
    }
}