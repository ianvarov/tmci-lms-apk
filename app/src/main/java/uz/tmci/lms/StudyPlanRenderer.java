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

public final class StudyPlanRenderer {
    public interface UrlOpener { void open(String url); }

    private StudyPlanRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        Elements sems = doc.select("main#sp-main section.sp-card");

        int totalCredits = 0, doneCount = 0, totalSubjects = 0;
        for (Element sec : sems) {
            for (Element tr : sec.select("tbody tr")) {
                Elements tds = tr.select("td");
                if (tds.size() < 3) continue;
                totalSubjects++;
                try { totalCredits += Integer.parseInt(tds.get(1).text().replaceAll("[^0-9]", "")); }
                catch (Exception ignored) {}
                if (!tds.get(2).text().trim().isEmpty()) doneCount++;
            }
        }

        root.addView(UiKit.header(ctx, "Shaxsiy reja", totalSubjects + " ta fan · " + totalCredits + " kredit", onRefresh));

        LinearLayout strip = new LinearLayout(ctx);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.addView(kpi(ctx, "SEMESTR", String.valueOf(sems.size()), UiKit.brand(ctx)), kpiLp(ctx, 8));
        strip.addView(kpi(ctx, "KREDIT", String.valueOf(totalCredits), UiKit.infoFg(ctx)), kpiLp(ctx, 8));
        strip.addView(kpi(ctx, "YOPILGAN", doneCount + "/" + totalSubjects, UiKit.okFg(ctx)), kpiLp(ctx, 0));
        root.addView(strip, UiKit.vParams(UiKit.dp(ctx, 16)));

        if (sems.isEmpty()) {
            root.addView(UiKit.emptyState(ctx, "Reja topilmadi", "Yangilab ko'ring.",
                    "Portalda ochish", () -> opener.open("https://lms.tmci.uz/student/study-plan")));
            return;
        }

        for (Element sec : sems) {
            String title = sec.select("h2").text().trim();
            Elements rows = sec.select("tbody tr");
            if (rows.isEmpty()) continue;

            TextView sh = UiKit.text(ctx, title.toUpperCase(Locale.US), 11.5f, UiKit.brand(ctx), true);
            sh.setLetterSpacing(0.06f);
            sh.setPadding(UiKit.dp(ctx, 2), UiKit.dp(ctx, 2), 0, UiKit.dp(ctx, 8));
            root.addView(sh);

            LinearLayout card = UiKit.card(ctx, 14, 6);
            for (int i = 0; i < rows.size(); i++) {
                Elements tds = rows.get(i).select("td");
                if (tds.size() < 3) continue;
                String subj = tds.get(0).text().trim();
                String cred = tds.get(1).text().trim();
                String grade = tds.get(2).text().trim();

                LinearLayout r = new LinearLayout(ctx);
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(0, UiKit.dp(ctx, 11), 0, UiKit.dp(ctx, 11));

                LinearLayout left = new LinearLayout(ctx);
                left.setOrientation(LinearLayout.VERTICAL);
                TextView sv = UiKit.text(ctx, subj, 13.5f, UiKit.ink(ctx), true);
                sv.setMaxLines(2);
                left.addView(sv);
                left.addView(UiKit.text(ctx, cred + " kredit", 11.5f, UiKit.muted(ctx), false));
                r.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                int fg, bg;
                String gText = grade.isEmpty() ? "—" : grade;
                if (grade.equals("5")) { fg = UiKit.okFg(ctx); bg = UiKit.okBg(ctx); }
                else if (grade.equals("4")) { fg = UiKit.infoFg(ctx); bg = UiKit.infoBg(ctx); }
                else if (grade.equals("3")) { fg = UiKit.warnFg(ctx); bg = UiKit.warnBg(ctx); }
                else { fg = UiKit.muted(ctx); bg = UiKit.surface2(ctx); }

                TextView gb = UiKit.badge(ctx, gText, fg, bg);
                gb.setTextSize(13.5f);
                gb.setMinWidth(UiKit.dp(ctx, 36));
                LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                glp.leftMargin = UiKit.dp(ctx, 10);
                r.addView(gb, glp);

                card.addView(r);
                if (i < rows.size() - 1) card.addView(UiKit.divider(ctx));
            }
            root.addView(card, UiKit.vParams(UiKit.dp(ctx, 14)));
        }
    }

    private static LinearLayout kpi(Context ctx, String lbl, String val, int color) {
        LinearLayout b = UiKit.card(ctx, 10, 12);
        b.setGravity(Gravity.CENTER);
        b.addView(UiKit.text(ctx, val, 20, color, true));
        TextView l = UiKit.text(ctx, lbl, 10, UiKit.muted(ctx), true);
        l.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
        b.addView(l);
        return b;
    }

    private static LinearLayout.LayoutParams kpiLp(Context ctx, int rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = UiKit.dp(ctx, rightDp);
        return lp;
    }
}