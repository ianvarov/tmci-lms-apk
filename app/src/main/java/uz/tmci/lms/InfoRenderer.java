package uz.tmci.lms;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

public final class InfoRenderer {
    public interface UrlOpener { void open(String url); }

    private InfoRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        root.addView(UiKit.header(ctx, "Maʼlumot", "Talaba profili va kontrakt", onRefresh));

        Element heroName = doc.selectFirst("main#sp-main h1");
        LinearLayout hero = new LinearLayout(ctx);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(UiKit.heroBg(ctx, 22));
        hero.setElevation(UiKit.dp(ctx, 4));
        hero.setPadding(UiKit.dp(ctx, 20), UiKit.dp(ctx, 20), UiKit.dp(ctx, 20), UiKit.dp(ctx, 20));
        hero.addView(UiKit.text(ctx, "TMCI TALABA PROFILI", 11, Color.parseColor("#FECDD3"), true));
        TextView hn = UiKit.text(ctx, heroName != null ? heroName.text().trim() : "Shaxsiy ma'lumotlar", 20, Color.WHITE, true);
        hn.setPadding(0, UiKit.dp(ctx, 6), 0, 0);
        hero.addView(hn);
        root.addView(hero, UiKit.vParams(UiKit.dp(ctx, 14)));

        Elements sections = doc.select("main#sp-main section.sp-card");
        for (Element sec : sections) {
            String h = sec.select("h2").text().trim();
            Elements pairs = sec.select("dl > div");
            if (pairs.isEmpty()) continue;

            LinearLayout card = UiKit.card(ctx, 16, 14);
            if (!h.isEmpty()) {
                TextView title = UiKit.text(ctx, h, 14, UiKit.brand(ctx), true);
                title.setPadding(0, 0, 0, UiKit.dp(ctx, 8));
                card.addView(title);
            }

            for (int i = 0; i < pairs.size(); i++) {
                Element p = pairs.get(i);
                String k = p.select("dt").text().trim();
                String v = p.select("dd").text().trim();
                if (k.isEmpty() && v.isEmpty()) continue;

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(0, UiKit.dp(ctx, 9), 0, UiKit.dp(ctx, 9));
                row.addView(UiKit.text(ctx, k, 11, UiKit.muted(ctx), false));
                TextView vv = UiKit.text(ctx, v.isEmpty() ? "—" : v, 14, UiKit.ink(ctx), true);
                vv.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
                row.addView(vv);
                card.addView(row);
                if (i < pairs.size() - 1) card.addView(UiKit.divider(ctx));
            }
            root.addView(card, UiKit.vParams(UiKit.dp(ctx, 14)));
        }

        Element payLink = doc.selectFirst("a[href*=payment-history]");
        String payUrl = payLink != null ? payLink.absUrl("href") : "https://lms.tmci.uz/student/info/payment-history";
        TextView btn = UiKit.primaryButton(ctx, "To‘lovlar tarixini ko‘rish", () -> opener.open(payUrl));
        LinearLayout.LayoutParams lp = UiKit.vParams(UiKit.dp(ctx, 12));
        btn.setGravity(Gravity.CENTER);
        root.addView(btn, lp);
    }
}