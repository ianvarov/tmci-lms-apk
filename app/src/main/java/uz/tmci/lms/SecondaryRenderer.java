package uz.tmci.lms;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

public final class SecondaryRenderer {
    public interface UrlOpener { void open(String url); }

    private SecondaryRenderer() {}

    public static void render(Context ctx, LinearLayout root, String title, String subtitle,
                              String url, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        root.addView(UiKit.header(ctx, title, subtitle, onRefresh));

        Element main = doc.selectFirst("main#sp-main");
        if (main == null) {
            root.addView(UiKit.emptyState(ctx, "Ma'lumot yo'q", "Qayta yangilab ko'ring.",
                    "Portalda ochish", () -> opener.open(url)));
            return;
        }

        // Info notice banner (e.g. evaluation / FAQ CTA)
        Element infoBox = main.selectFirst("section.border-ruby\\/20, div.border-info\\/25");
        if (infoBox != null) {
            LinearLayout banner = UiKit.card(ctx, 16, 14);
            String bt = infoBox.select("h2").text().trim();
            String bp = infoBox.select("p").text().trim();
            if (!bt.isEmpty()) banner.addView(UiKit.text(ctx, bt, 14.5f, UiKit.brand(ctx), true));
            if (!bp.isEmpty()) {
                TextView pTv = UiKit.text(ctx, bp, 12.5f, UiKit.muted(ctx), false);
                pTv.setPadding(0, UiKit.dp(ctx, 5), 0, 0);
                banner.addView(pTv);
            }
            Element cta = infoBox.selectFirst("a");
            if (cta != null) {
                String cUrl = cta.absUrl("href");
                TextView btn = UiKit.primaryButton(ctx, cta.text().trim(), () -> opener.open(cUrl));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = UiKit.dp(ctx, 12);
                banner.addView(btn, lp);
            }
            root.addView(banner, UiKit.vParams(UiKit.dp(ctx, 14)));
        }

        // Content cards or clean empty state
        Elements cards = main.select("section.sp-card, article.sp-card");
        int rendered = 0;
        for (Element sec : cards) {
            String h = sec.select("h2, h3").text().trim();
            String body = sec.select("p").text().trim();
            if (h.isEmpty() && body.isEmpty()) continue;
            LinearLayout c = UiKit.card(ctx, 16, 14);
            if (!h.isEmpty()) c.addView(UiKit.text(ctx, h, 15, UiKit.ink(ctx), true));
            if (!body.isEmpty()) {
                TextView b = UiKit.text(ctx, body, 13, UiKit.muted(ctx), false);
                b.setPadding(0, UiKit.dp(ctx, h.isEmpty() ? 0 : 4), 0, 0);
                c.addView(b);
            }
            root.addView(c, UiKit.vParams(UiKit.dp(ctx, 12)));
            rendered++;
        }

        if (rendered == 0) {
            String emptyMsg = main.select("div.sp-card p.text-muted").text().trim();
            if (emptyMsg.isEmpty()) emptyMsg = "Hozircha hech narsa yo'q.";
            root.addView(UiKit.emptyState(ctx, title, emptyMsg,
                    "Portalda ochish", () -> opener.open(url)));
        }
    }
}