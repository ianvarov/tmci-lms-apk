package uz.tmci.lms;

import android.content.Context;
import android.view.Gravity;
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
    private static final Pattern SCORE_PAT = Pattern.compile("(Yakuniy|JN|ON)\\s*\\([^)]*\\)\\s*-\\s*(\\d+)");

    private GradesRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        Elements sections = doc.select("section.sp-card");

        int totalCount = 0, c5 = 0, c4 = 0, c3 = 0, cR = 0;
        double sum = 0;
        for (Element sec : sections) {
            for (Element tr : sec.select("tbody tr")) {
                if (tr.selectFirst("td[colspan]") != null) continue;
                Elements tds = tr.select("td");
                if (tds.size() < 5) continue;
                String g = tds.get(4).text().trim().toUpperCase(Locale.US);
                if (g.equals("5")) { c5++; sum += 5; totalCount++; }
                else if (g.equals("4")) { c4++; sum += 4; totalCount++; }
                else if (g.equals("3")) { c3++; sum += 3; totalCount++; }
                else if (g.startsWith("R")) { cR++; }
            }
        }

        String avgStr = totalCount > 0 ? String.format(Locale.US, "%.2f", sum / totalCount) : "—";
        root.addView(UiKit.header(ctx, "Mening baholarim", "O'rtacha baho: " + avgStr, onRefresh));

        if (totalCount > 0 || cR > 0) {
            LinearLayout strip = new LinearLayout(ctx);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            strip.addView(statChip(ctx, "A'lo (5)", String.valueOf(c5), UiKit.okFg(ctx), UiKit.okBg(ctx)), chipLp(ctx, 8));
            strip.addView(statChip(ctx, "Yaxshi (4)", String.valueOf(c4), UiKit.infoFg(ctx), UiKit.infoBg(ctx)), chipLp(ctx, 8));
            strip.addView(statChip(ctx, "Qoniq. (3)", String.valueOf(c3), UiKit.warnFg(ctx), UiKit.warnBg(ctx)), chipLp(ctx, 8));
            strip.addView(statChip(ctx, "Retake", String.valueOf(cR), UiKit.errFg(ctx), UiKit.errBg(ctx)), chipLp(ctx, 0));
            root.addView(strip, UiKit.vParams(UiKit.dp(ctx, 14)));
        }

        if (sections.isEmpty()) {
            root.addView(UiKit.emptyState(ctx, "Baholar topilmadi", "Yangilab ko'ring yoki portaldan oching.",
                    "Portalda ochish", () -> opener.open("https://lms.tmci.uz/student/grades")));
            return;
        }

        for (Element sec : sections) {
            String year = sec.select("h2").text().trim();
            Elements rows = sec.select("tbody tr");
            if (rows.isEmpty()) continue;

            if (!year.isEmpty()) {
                TextView yh = UiKit.text(ctx, year, 13, UiKit.brand(ctx), true);
                yh.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 8));
                root.addView(yh);
            }

            LinearLayout card = UiKit.card(ctx, 14, 6);
            int added = 0;
            for (Element tr : rows) {
                Element span = tr.selectFirst("td[colspan]");
                if (span != null) {
                    if (added > 0) card.addView(UiKit.divider(ctx));
                    TextView sem = UiKit.text(ctx, span.text().trim(), 12, UiKit.muted(ctx), true);
                    sem.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 4));
                    card.addView(sem);
                    continue;
                }
                Elements tds = tr.select("td");
                if (tds.size() < 5) continue;

                String subj = tds.get(0).text().trim();
                String rawBreak = tds.get(1).text().trim();
                String total = tds.get(3).text().trim();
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

                // Clean mini score pills
                LinearLayout pills = new LinearLayout(ctx);
                pills.setOrientation(LinearLayout.HORIZONTAL);
                pills.setPadding(0, UiKit.dp(ctx, 6), 0, 0);
                Matcher m = SCORE_PAT.matcher(rawBreak);
                int pillCount = 0;
                while (m.find() && pillCount < 3) {
                    String k = m.group(1).equals("Yakuniy") ? "YN" : m.group(1);
                    String v = m.group(2);
                    TextView mp = UiKit.badge(ctx, k + " " + v, UiKit.muted(ctx), UiKit.surface2(ctx));
                    mp.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 3), UiKit.dp(ctx, 8), UiKit.dp(ctx, 3));
                    mp.setTextSize(10.5f);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = UiKit.dp(ctx, 5);
                    pills.addView(mp, lp);
                    pillCount++;
                }
                if (!total.isEmpty()) {
                    TextView tp = UiKit.badge(ctx, total + " ball", UiKit.brand(ctx), UiKit.brandSoft(ctx));
                    tp.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 3), UiKit.dp(ctx, 8), UiKit.dp(ctx, 3));
                    tp.setTextSize(10.5f);
                    pills.addView(tp);
                }
                if (pills.getChildCount() > 0) left.addView(pills);

                r.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                String gu = grade.toUpperCase(Locale.US);
                int fg = gu.equals("5") ? UiKit.okFg(ctx)
                        : gu.equals("4") ? UiKit.infoFg(ctx)
                        : gu.equals("3") ? UiKit.warnFg(ctx)
                        : UiKit.errFg(ctx);
                int bg = gu.equals("5") ? UiKit.okBg(ctx)
                        : gu.equals("4") ? UiKit.infoBg(ctx)
                        : gu.equals("3") ? UiKit.warnBg(ctx)
                        : UiKit.errBg(ctx);

                TextView gBadge = UiKit.badge(ctx, grade.isEmpty() ? "—" : grade, fg, bg);
                gBadge.setTextSize(15);
                gBadge.setMinWidth(UiKit.dp(ctx, 42));
                gBadge.setPadding(UiKit.dp(ctx, 10), UiKit.dp(ctx, 7), UiKit.dp(ctx, 10), UiKit.dp(ctx, 7));
                LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                glp.leftMargin = UiKit.dp(ctx, 10);
                r.addView(gBadge, glp);

                card.addView(r);
                added++;
            }
            if (added > 0) root.addView(card, UiKit.vParams(UiKit.dp(ctx, 14)));
        }
    }

    private static LinearLayout statChip(Context ctx, String label, String value, int fg, int bg) {
        LinearLayout b = new LinearLayout(ctx);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(UiKit.round(ctx, bg, 0, 0, 16));
        b.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 10), UiKit.dp(ctx, 8), UiKit.dp(ctx, 10));
        b.addView(UiKit.text(ctx, value, 19, fg, true));
        TextView l = UiKit.text(ctx, label, 10, fg, true);
        l.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
        l.setMaxLines(1);
        b.addView(l);
        return b;
    }

    private static LinearLayout.LayoutParams chipLp(Context ctx, int rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = UiKit.dp(ctx, rightDp);
        return lp;
    }
}