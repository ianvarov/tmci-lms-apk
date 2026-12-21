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
        root.addView(UiKit.header(ctx, "Profil", "Talaba ID va kontrakt", onRefresh));

        Element heroName = doc.selectFirst("main#sp-main h1");
        LinearLayout idCard = new LinearLayout(ctx);
        idCard.setOrientation(LinearLayout.VERTICAL);
        idCard.setBackground(UiKit.idCardBg(ctx, 24));
        idCard.setPadding(UiKit.dp(ctx, 22), UiKit.dp(ctx, 22), UiKit.dp(ctx, 22), UiKit.dp(ctx, 22));
        idCard.addView(UiKit.text(ctx, "DIGITAL STUDENT ID  ·  TMCI", 10.5f, UiKit.brand(ctx), true));
        TextView hn = UiKit.text(ctx, heroName != null ? heroName.text().trim() : "TMCI Student", 22, Color.WHITE, true);
        hn.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 4));
        idCard.addView(hn);
        idCard.addView(UiKit.text(ctx, "Tashkent Metropolitan College / Institute", 12, UiKit.muted(ctx), false));
        root.addView(idCard, UiKit.vParams(UiKit.dp(ctx, 16)));

        for (Element sec : doc.select("main#sp-main section.sp-card")) {
            String h = sec.select("h2").text().trim();
            Elements pairs = sec.select("dl > div");
            if (pairs.isEmpty()) continue;
            LinearLayout card = UiKit.card(ctx, 16, 12);
            if (!h.isEmpty()) {
                TextView title = UiKit.text(ctx, h.toUpperCase(), 11, UiKit.brand(ctx), true);
                title.setLetterSpacing(0.06f);
                title.setPadding(0, 0, 0, UiKit.dp(ctx, 6));
                card.addView(title);
            }
            for (int i = 0; i < pairs.size(); i++) {
                Element p = pairs.get(i);
                String k = p.select("dt").text().trim();
                String v = p.select("dd").text().trim();
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(0, UiKit.dp(ctx, 9), 0, UiKit.dp(ctx, 9));
                row.addView(UiKit.text(ctx, k, 11, UiKit.muted(ctx), false));
                TextView vv = UiKit.text(ctx, v.isEmpty() ? "—" : v, 14.5f, UiKit.ink(ctx), true);
                vv.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
                row.addView(vv);
                card.addView(row);
                if (i < pairs.size() - 1) card.addView(UiKit.divider(ctx));
            }
            root.addView(card, UiKit.vParams(UiKit.dp(ctx, 14)));
        }

        Element pay = doc.selectFirst("a[href*=payment-history]");
        String payUrl = pay != null ? pay.absUrl("href") : "https://lms.tmci.uz/student/info/payment-history";
        TextView btn = UiKit.primaryButton(ctx, "To‘lovlar tarixi", () -> opener.open(payUrl));
        btn.setGravity(Gravity.CENTER);
        root.addView(btn, UiKit.vParams(UiKit.dp(ctx, 12)));
    }
}