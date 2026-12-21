package uz.tmci.lms;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScheduleRenderer {
    public interface UrlOpener { void open(String url); }
    private static int filter = 2;
    private static final String[] MONTHS = {"Yan","Fev","Mar","Apr","May","Iyun","Iyul","Avg","Sen","Okt","Noy","Dek"};
    private static final String[] DAYS = {"Yakshanba","Dushanba","Seshanba","Chorshanba","Payshanba","Juma","Shanba"};

    private ScheduleRenderer() {}

    public static void render(Context ctx, LinearLayout root, String html, Runnable onRefresh, UrlOpener opener) {
        root.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        Element script = doc.selectFirst("script#sp-schedule-data");
        List<JSONObject> events = new ArrayList<>();
        String defaultDate = "";
        if (script != null) {
            try {
                JSONObject data = new JSONObject(script.data());
                defaultDate = data.optString("defaultDate", "");
                JSONArray arr = data.optJSONArray("events");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject e = arr.optJSONObject(i);
                        if (e != null) events.add(e);
                    }
                }
            } catch (Exception ignored) {}
        }
        Collections.sort(events, (a, b) -> a.optString("start").compareTo(b.optString("start")));
        root.addView(UiKit.header(ctx, "Jadval", events.size() + " ta dars", onRefresh));

        LinearLayout chips = new LinearLayout(ctx);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"Bugun", "Hafta", "Barchasi"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            boolean active = (idx == filter);
            TextView ch = UiKit.text(ctx, labels[i], 12.5f, active ? Color.WHITE : UiKit.muted(ctx), true);
            ch.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 9), UiKit.dp(ctx, 16), UiKit.dp(ctx, 9));
            ch.setBackground(UiKit.ripple(ctx, active
                    ? UiKit.spotlightBg(ctx, 99)
                    : UiKit.round(ctx, UiKit.surface(ctx), UiKit.line(ctx), 1, 99)));
            ch.setOnClickListener(v -> { filter = idx; render(ctx, root, html, onRefresh, opener); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = UiKit.dp(ctx, 8);
            chips.addView(ch, lp);
        }
        root.addView(chips, UiKit.vParams(UiKit.dp(ctx, 16)));

        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        String today = defaultDate.length() >= 10 ? defaultDate.substring(0, 10) : iso.format(cal.getTime());
        cal.add(Calendar.DAY_OF_YEAR, 7);
        String weekEnd = iso.format(cal.getTime());

        Map<String, List<JSONObject>> map = new LinkedHashMap<>();
        for (JSONObject e : events) {
            String s = e.optString("start", "");
            if (s.length() < 10) continue;
            String d = s.substring(0, 10);
            if (filter == 0 && !d.equals(today)) continue;
            if (filter == 1 && (d.compareTo(today) < 0 || d.compareTo(weekEnd) > 0)) continue;
            map.computeIfAbsent(d, k -> new ArrayList<>()).add(e);
        }

        if (map.isEmpty()) {
            root.addView(UiKit.emptyState(ctx, "Bu oraliqda dars yo'q", "Barchasi filtrini tanlang.",
                    "Barchasini ko'rish", () -> { filter = 2; render(ctx, root, html, onRefresh, opener); }));
            return;
        }

        for (Map.Entry<String, List<JSONObject>> entry : map.entrySet()) {
            String title = fmtDate(entry.getKey());
            if (entry.getKey().equals(today)) title = "BUGUN · " + title.toUpperCase(Locale.US);
            TextView dh = UiKit.text(ctx, title, 11.5f, UiKit.brand(ctx), true);
            dh.setLetterSpacing(0.06f);
            dh.setPadding(UiKit.dp(ctx, 2), UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 10));
            root.addView(dh);

            List<JSONObject> list = entry.getValue();
            for (int i = 0; i < list.size(); i++) {
                JSONObject e = list.get(i);
                String subj = e.optString("subject", "Fan");
                String type = e.optString("type", "");
                String st = timeOf(e.optString("start", ""));
                String et = timeOf(e.optString("end", ""));
                boolean cancelled = e.optBoolean("cancelled", false);
                JSONObject ci = e.optJSONObject("check_in");
                boolean ok = ci != null && ci.optBoolean("ok", false);
                int dotColor = cancelled ? UiKit.errFg(ctx) : (ok ? UiKit.okFg(ctx) : UiKit.brand(ctx));

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);

                // Timeline column
                LinearLayout rail = new LinearLayout(ctx);
                rail.setOrientation(LinearLayout.VERTICAL);
                rail.setGravity(Gravity.CENTER_HORIZONTAL);
                View topL = new View(ctx);
                topL.setBackgroundColor(i == 0 ? Color.TRANSPARENT : UiKit.line(ctx));
                rail.addView(topL, new LinearLayout.LayoutParams(UiKit.dp(ctx, 2), UiKit.dp(ctx, 22)));
                View dot = new View(ctx);
                dot.setBackground(UiKit.round(ctx, dotColor, 0, 0, 99));
                rail.addView(dot, new LinearLayout.LayoutParams(UiKit.dp(ctx, 10), UiKit.dp(ctx, 10)));
                View botL = new View(ctx);
                botL.setBackgroundColor(i == list.size() - 1 ? Color.TRANSPARENT : UiKit.line(ctx));
                rail.addView(botL, new LinearLayout.LayoutParams(UiKit.dp(ctx, 2), UiKit.dp(ctx, 28)));
                row.addView(rail, new LinearLayout.LayoutParams(UiKit.dp(ctx, 24), LinearLayout.LayoutParams.WRAP_CONTENT));

                LinearLayout card = UiKit.card(ctx, 14, 12);
                card.setBackground(UiKit.ripple(ctx, UiKit.round(ctx, UiKit.surface(ctx), UiKit.line(ctx), 1, 18)));
                card.setOnClickListener(v -> opener.open("https://lms.tmci.uz/student/schedule"));

                LinearLayout inner = new LinearLayout(ctx);
                inner.setOrientation(LinearLayout.HORIZONTAL);
                inner.setGravity(Gravity.CENTER_VERTICAL);

                LinearLayout info = new LinearLayout(ctx);
                info.setOrientation(LinearLayout.VERTICAL);
                info.addView(UiKit.text(ctx, st + " – " + et, 11.5f, UiKit.brand(ctx), true));
                TextView sTv = UiKit.text(ctx, subj, 14.5f, UiKit.ink(ctx), true);
                sTv.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
                sTv.setMaxLines(2);
                info.addView(sTv);
                if (!type.isEmpty()) {
                    info.addView(UiKit.text(ctx, type, 11.5f, UiKit.muted(ctx), false));
                }
                inner.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                if (cancelled) inner.addView(UiKit.badge(ctx, "Bekor", UiKit.errFg(ctx), UiKit.errBg(ctx)));
                else if (ok) {
                    FrameLayout ck = new FrameLayout(ctx);
                    ck.setBackground(UiKit.round(ctx, UiKit.okBg(ctx), 0, 0, 99));
                    ck.addView(UiKit.icon(ctx, R.drawable.ic_check, 14, UiKit.okFg(ctx)),
                            new FrameLayout.LayoutParams(UiKit.dp(ctx, 14), UiKit.dp(ctx, 14), Gravity.CENTER));
                    inner.addView(ck, new LinearLayout.LayoutParams(UiKit.dp(ctx, 26), UiKit.dp(ctx, 26)));
                }
                card.addView(inner);

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                clp.leftMargin = UiKit.dp(ctx, 6);
                clp.bottomMargin = UiKit.dp(ctx, 8);
                row.addView(card, clp);
                root.addView(row);
            }
            View sp = new View(ctx);
            root.addView(sp, new LinearLayout.LayoutParams(1, UiKit.dp(ctx, 8)));
        }
    }

    private static String fmtDate(String iso) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso);
            Calendar c = Calendar.getInstance();
            c.setTime(d);
            return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)] + " · " + DAYS[c.get(Calendar.DAY_OF_WEEK) - 1];
        } catch (Exception e) { return iso; }
    }

    private static String timeOf(String iso) {
        int t = iso.indexOf('T');
        if (t >= 0 && iso.length() >= t + 6) return iso.substring(t + 1, t + 6);
        int sp = iso.indexOf(' ');
        if (sp >= 0 && iso.length() >= sp + 6) return iso.substring(sp + 1, sp + 6);
        return "--:--";
    }
}