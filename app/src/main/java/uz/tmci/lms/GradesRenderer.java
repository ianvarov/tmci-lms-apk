package uz.tmci.lms;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GradesRenderer {
    public interface UrlOpener { void open(String url); }
    private static final Pattern SCORE = Pattern.compile("(Yakuniy|JN|ON)\\s*\\([^)]*\\)\\s*-\\s*(\\d+)");

    private GradesRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        Elements sections = doc.select("section.sp-card");

        int total = 0, c5 = 0, c4 = 0, c3 = 0, cR = 0;
        double sum = 0;
        for (Element sec : sections) {
            for (Element tr : sec.select("tbody tr")) {
                if (tr.selectFirst("td[colspan]") != null) continue;
                Elements tds = tr.select("td");
                if (tds.size() < 5) continue;
                String g = tds.get(4).text().trim().toUpperCase(Locale.US);
                if (g.equals("5")) { c5++; sum += 5; total++; }
                else if (g.equals("4")) { c4++; sum += 4; total++; }
                else if (g.equals("3")) { c3++; sum += 3; total++; }
                else if (g.startsWith("R")) cR++;
            }
        }

        root.addView(UiKit.header(ctx, "Baholar", "Akademik natijalar", onRefresh));

        // GPA Hero Card with Distribution Bars
        int maxCount = Math.max(1, c5 + c4 + c3 + cR);
        String avg = total > 0 ? String.format(Locale.US, "%.2f", sum / total) : "—";
        LinearLayout hero = new LinearLayout(ctx);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setBackground(UiKit.spotlightBg(ctx, 24));
        hero.setPadding(UiKit.dp(ctx, 20), UiKit.dp(ctx, 18), UiKit.dp(ctx, 18), UiKit.dp(ctx, 18));

        LinearLayout gpaCol = new LinearLayout(ctx);
        gpaCol.setOrientation(LinearLayout.VERTICAL);
        gpaCol.addView(UiKit.text(ctx, "O'RTACHA GPA", 10, Color.parseColor("#FECDD3"), true));
        gpaCol.addView(UiKit.text(ctx, avg, 34, Color.WHITE, true));
        gpaCol.addView(UiKit.text(ctx, total + " ta fan", 11.5f, Color.parseColor("#FFE4E6"), false));
        hero.addView(gpaCol, new LinearLayout.LayoutParams(UiKit.dp(ctx, 118), LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout bars = new LinearLayout(ctx);
        bars.setOrientation(LinearLayout.VERTICAL);
        bars.addView(distRow(ctx, "5", c5, maxCount, UiKit.okFg(ctx)));
        bars.addView(distRow(ctx, "4", c4, maxCount, UiKit.infoFg(ctx)));
        bars.addView(distRow(ctx, "3", c3, maxCount, UiKit.warnFg(ctx)));
        bars.addView(distRow(ctx, "R", cR, maxCount, UiKit.errFg(ctx)));
        hero.addView(bars, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(hero, UiKit.vParams(UiKit.dp(ctx, 16)));

        for (Element sec : sections) {
            String year = sec.select("h2").text().trim();
            Elements rows = sec.select("tbody tr");
            if (rows.isEmpty()) continue;
            if (!year.isEmpty()) {
                TextView yh = UiKit.text(ctx, year, 11.5f, UiKit.brand(ctx), true);
                yh.setLetterSpacing(0.06f);
                yh.setPadding(UiKit.dp(ctx, 2), UiKit.dp(ctx, 2), 0, UiKit.dp(ctx, 8));
                root.addView(yh);
            }
            LinearLayout card = UiKit.card(ctx, 14, 6);
            int added = 0;
            for (Element tr : rows) {
                Element span = tr.selectFirst("td[colspan]");
                if (span != null) {
                    if (added > 0) card.addView(UiKit.divider(ctx));
                    TextView sem = UiKit.text(ctx, span.text().trim(), 11.5f, UiKit.muted(ctx), true);
                    sem.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 4));
                    card.addView(sem);
                    continue;
                }
                Elements tds = tr.select("td");
                if (tds.size() < 5) continue;
                String subj = tds.get(0).text().trim();
                String raw = tds.get(1).text().trim();
                String tot = tds.get(3).text().trim();
                String grade = tds.get(4).text().trim();

                if (added > 0) card.addView(UiKit.divider(ctx));
                LinearLayout r = new LinearLayout(ctx);
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));

                LinearLayout left = new LinearLayout(ctx);
                left.setOrientation(LinearLayout.VERTICAL);
                TextView sv = UiKit.text(ctx, subj, 14, UiKit.ink(ctx), true);
                sv.setMaxLines(2);
                left.addView(sv);

                LinearLayout pills = new LinearLayout(ctx);
                pills.setOrientation(LinearLayout.HORIZONTAL);
                pills.setPadding(0, UiKit.dp(ctx, 6), 0, 0);
                Matcher m = SCORE.matcher(raw);
                int cnt = 0;
                while (m.find() && cnt < 3) {
                    String k = m.group(1).equals("Yakuniy") ? "YN" : m.group(1);
                    TextView mp = UiKit.badge(ctx, k + " " + m.group(2), UiKit.muted(ctx), UiKit.surface2(ctx));
                    mp.setPadding(UiKit.dp(ctx, 7), UiKit.dp(ctx, 3), UiKit.dp(ctx, 7), UiKit.dp(ctx, 3));
                    mp.setTextSize(10);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = UiKit.dp(ctx, 5);
                    pills.addView(mp, lp);
                    cnt++;
                }
                if (!tot.isEmpty()) {
                    TextView tp = UiKit.badge(ctx, tot + " ball", UiKit.brand(ctx), UiKit.brandSoft(ctx));
                    tp.setPadding(UiKit.dp(ctx, 7), UiKit.dp(ctx, 3), UiKit.dp(ctx, 7), UiKit.dp(ctx, 3));
                    tp.setTextSize(10);
                    pills.addView(tp);
                }
                if (pills.getChildCount() > 0) left.addView(pills);
                r.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                String gu = grade.toUpperCase(Locale.US);
                int fg = gu.equals("5") ? UiKit.okFg(ctx) : gu.equals("4") ? UiKit.infoFg(ctx) : gu.equals("3") ? UiKit.warnFg(ctx) : UiKit.errFg(ctx);
                int bg = gu.equals("5") ? UiKit.okBg(ctx) : gu.equals("4") ? UiKit.infoBg(ctx) : gu.equals("3") ? UiKit.warnBg(ctx) : UiKit.errBg(ctx);
                TextView gb = UiKit.badge(ctx, grade.isEmpty() ? "—" : grade, fg, bg);
                gb.setTextSize(15);
                gb.setMinWidth(UiKit.dp(ctx, 40));
                gb.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8));
                LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                glp.leftMargin = UiKit.dp(ctx, 10);
                r.addView(gb, glp);
                card.addView(r);
                added++;
            }
            if (added > 0) root.addView(card, UiKit.vParams(UiKit.dp(ctx, 14)));
        }
    }

    private static LinearLayout distRow(Context ctx, String lbl, int count, int max, int color) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, UiKit.dp(ctx, 3), 0, UiKit.dp(ctx, 3));
        TextView l = UiKit.text(ctx, lbl, 11, Color.WHITE, true);
        l.setMinWidth(UiKit.dp(ctx, 16));
        row.addView(l);
        View pb = UiKit.progressBar(ctx, Math.round(count * 100f / max), color);
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(0, UiKit.dp(ctx, 6), 1f);
        pblp.leftMargin = UiKit.dp(ctx, 6);
        pblp.rightMargin = UiKit.dp(ctx, 8);
        row.addView(pb, pblp);
        TextView c = UiKit.text(ctx, String.valueOf(count), 11, Color.parseColor("#FFE4E6"), true);
        c.setMinWidth(UiKit.dp(ctx, 18));
        row.addView(c);
        return row;
    }
}