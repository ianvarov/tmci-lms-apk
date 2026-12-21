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

public final class BooksRenderer {
    public interface UrlOpener { void open(String url); }

    private BooksRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        String countText = doc.select("main#sp-main h2").text().trim();
        root.addView(UiKit.header(ctx, "Kutubxona", countText.isEmpty() ? "TMCI katalog" : countText, onRefresh));

        // Quick library links
        LinearLayout links = new LinearLayout(ctx);
        links.setOrientation(LinearLayout.HORIZONTAL);
        TextView bEbsco = UiKit.text(ctx, "EBSCO Resurslar", 12, Color.WHITE, true);
        bEbsco.setGravity(Gravity.CENTER);
        bEbsco.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 10));
        bEbsco.setBackground(UiKit.ripple(ctx, UiKit.spotlightBg(ctx, 14)));
        bEbsco.setOnClickListener(v -> opener.open("https://research.ebsco.com/c/kxkitg"));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        l1.rightMargin = UiKit.dp(ctx, 8);
        links.addView(bEbsco, l1);

        TextView bHolds = UiKit.text(ctx, "Mening bronlarim", 12, UiKit.ink(ctx), true);
        bHolds.setGravity(Gravity.CENTER);
        bHolds.setPadding(0, UiKit.dp(ctx, 10), 0, UiKit.dp(ctx, 10));
        bHolds.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.surface(ctx), UiKit.line(ctx), 1, 14)));
        bHolds.setOnClickListener(v -> opener.open("https://lms.tmci.uz/student/books/holds"));
        links.addView(bHolds, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(links, UiKit.vParams(UiKit.dp(ctx, 16)));

        Elements items = doc.select("main#sp-main ul.grid > li");
        if (items.isEmpty()) {
            root.addView(UiKit.emptyState(ctx, "Kitoblar topilmadi", "Qayta yangilang yoki portaldan qidiring.",
                    "Portalda qidirish", () -> opener.open("https://lms.tmci.uz/student/books")));
            return;
        }

        for (Element li : items) {
            String title = li.select("h3").text().trim();
            String author = li.select("p.font-medium.text-ink-2").text().trim();
            String avail = li.select("p.text-success").text().trim();
            Element readLink = li.selectFirst("a[href*=opac-retrieve-file]");

            LinearLayout c = UiKit.card(ctx, 15, 14);
            TextView tvT = UiKit.text(ctx, title, 14, UiKit.ink(ctx), true);
            tvT.setMaxLines(2);
            c.addView(tvT);

            if (!author.isEmpty()) {
                TextView tvA = UiKit.text(ctx, author, 12, UiKit.muted(ctx), false);
                tvA.setPadding(0, UiKit.dp(ctx, 3), 0, 0);
                c.addView(tvA);
            }

            if (!avail.isEmpty()) {
                LinearLayout aRow = new LinearLayout(ctx);
                aRow.setOrientation(LinearLayout.HORIZONTAL);
                aRow.setPadding(0, UiKit.dp(ctx, 7), 0, 0);
                aRow.addView(UiKit.badge(ctx, avail, UiKit.okFg(ctx), UiKit.okBg(ctx)));
                c.addView(aRow);
            }

            LinearLayout btns = new LinearLayout(ctx);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setPadding(0, UiKit.dp(ctx, 10), 0, 0);

            if (readLink != null) {
                String pdfUrl = readLink.absUrl("href");
                TextView bRead = UiKit.text(ctx, "O'qish (PDF)", 12, Color.WHITE, true);
                bRead.setGravity(Gravity.CENTER);
                bRead.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
                bRead.setBackground(UiKit.ripple(ctx, UiKit.spotlightBg(ctx, 12)));
                bRead.setOnClickListener(v -> opener.open(pdfUrl));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                rlp.rightMargin = UiKit.dp(ctx, 8);
                btns.addView(bRead, rlp);
            }

            TextView bHold = UiKit.text(ctx, "Bron qilish", 12, UiKit.brand(ctx), true);
            bHold.setGravity(Gravity.CENTER);
            bHold.setPadding(0, UiKit.dp(ctx, 8), 0, UiKit.dp(ctx, 8));
            bHold.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.brandSoft(ctx), 0, 0, 12)));
            bHold.setOnClickListener(v -> opener.open("https://lms.tmci.uz/student/books"));
            btns.addView(bHold, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            c.addView(btns);
            root.addView(c, UiKit.vParams(UiKit.dp(ctx, 10)));
        }
    }
}