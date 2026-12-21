package uz.tmci.lms;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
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
    private static int currentFilter = 2; // default: Barchasi (bo'sh chiqmasligi uchun)
    private static final String[] MONTHS = {"Yanvar","Fevral","Mart","Aprel","May","Iyun","Iyul","Avgust","Sentyabr","Oktyabr","Noyabr","Dekabr"};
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
        root.addView(UiKit.header(ctx, "Dars jadvali",
                events.isEmpty() ? "Ma'lumot yuklanmadi" : events.size() + " ta dars", onRefresh));

        LinearLayout chips = new LinearLayout(ctx);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels = {"Bugun", "Hafta", "Barchasi"};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean active = (idx == currentFilter);
            TextView chip = UiKit.text(ctx, labels[i], 13, active ? Color.WHITE : UiKit.ink(ctx), true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(UiKit.dp(ctx, 16), UiKit.dp(ctx, 9), UiKit.dp(ctx, 16), UiKit.dp(ctx, 9));
            chip.setBackground(UiKit.ripple(ctx, active
                    ? UiKit.heroBg(ctx, 99)
                    : UiKit.round(ctx, UiKit.surface(ctx), UiKit.line(ctx), 1, 99)));
            chip.setOnClickListener(v -> {
                currentFilter = idx;
                render(ctx, root, html, onRefresh, opener);
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = UiKit.dp(ctx, 8);
            chips.addView(chip, clp);
        }
        root.addView(chips, UiKit.vParams(UiKit.dp(ctx, 14)));

        SimpleDateFormat isoDay = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        String todayStr = defaultDate.length() >= 10 ? defaultDate.substring(0, 10) : isoDay.format(cal.getTime());
        cal.add(Calendar.DAY_OF_YEAR, 7);
        String weekEnd = isoDay.format(cal.getTime());

        Map<String, List<JSONObject>> grouped = new LinkedHashMap<>();
        for (JSONObject e : events) {
            String start = e.optString("start", "");
            if (start.length() < 10) continue;
            String day = start.substring(0, 10);
            if (currentFilter == 0 && !day.equals(todayStr)) continue;
            if (currentFilter == 1 && (day.compareTo(todayStr) < 0 || day.compareTo(weekEnd) > 0)) continue;
            grouped.computeIfAbsent(day, k -> new ArrayList<>()).add(e);
        }

        if (grouped.isEmpty()) {
            root.addView(UiKit.emptyState(ctx, "Bu oraliqda dars yo'q", "Boshqa filtrni tanlab ko'ring.",
                    "Barchasini ko'rish", () -> { currentFilter = 2; render(ctx, root, html, onRefresh, opener); }));
            return;
        }

        for (Map.Entry<String, List<JSONObject>> entry : grouped.entrySet()) {
            String pretty = formatUzDate(entry.getKey());
            if (entry.getKey().equals(todayStr)) pretty = "Bugun · " + pretty;
            TextView dh = UiKit.text(ctx, pretty, 13, UiKit.brand(ctx), true);
            dh.setPadding(UiKit.dp(ctx, 4), UiKit.dp(ctx, 4), 0, UiKit.dp(ctx, 8));
            root.addView(dh);

            LinearLayout dayCard = UiKit.card(ctx, 14, 4);
            List<JSONObject> list = entry.getValue();
            for (int i = 0; i < list.size(); i++) {
                JSONObject e = list.get(i);
                String subject = e.optString("subject", "Fan");
                String type = e.optString("type", "");
                String sTime = extractTime(e.optString("start", ""));
                String eTime = extractTime(e.optString("end", ""));
                boolean cancelled = e.optBoolean("cancelled", false);
                JSONObject ci = e.optJSONObject("check_in");
                boolean checked = ci != null && ci.optBoolean("ok", false);
                int barColor = cancelled ? UiKit.errFg(ctx) : safeColor(e.optString("color", ""), UiKit.brand(ctx));

                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, UiKit.dp(ctx, 12), 0, UiKit.dp(ctx, 12));
                row.setOnClickListener(v -> opener.open("https://lms.tmci.uz/student/schedule"));

                LinearLayout timeCol = new LinearLayout(ctx);
                timeCol.setOrientation(LinearLayout.VERTICAL);
                timeCol.setGravity(Gravity.END);
                timeCol.addView(UiKit.text(ctx, sTime, 13, UiKit.ink(ctx), true));
                timeCol.addView(UiKit.text(ctx, eTime, 11, UiKit.muted(ctx), false));
                row.addView(timeCol, new LinearLayout.LayoutParams(UiKit.dp(ctx, 48), LinearLayout.LayoutParams.WRAP_CONTENT));

                View bar = new View(ctx);
                bar.setBackground(UiKit.round(ctx, barColor, 0, 0, 99));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(UiKit.dp(ctx, 4), UiKit.dp(ctx, 34));
                blp.leftMargin = UiKit.dp(ctx, 12);
                blp.rightMargin = UiKit.dp(ctx, 12);
                row.addView(bar, blp);

                LinearLayout mid = new LinearLayout(ctx);
                mid.setOrientation(LinearLayout.VERTICAL);
                TextView st = UiKit.text(ctx, subject, 14, UiKit.ink(ctx), true);
                st.setMaxLines(2);
                mid.addView(st);
                if (!type.isEmpty()) {
                    TextView tvType = UiKit.text(ctx, type, 11.5f, UiKit.muted(ctx), false);
                    tvType.setPadding(0, UiKit.dp(ctx, 2), 0, 0);
                    mid.addView(tvType);
                }
                row.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                if (cancelled) {
                    row.addView(UiKit.badge(ctx, "Bekor", UiKit.errFg(ctx), UiKit.errBg(ctx)));
                } else if (checked) {
                    TextView ok = UiKit.text(ctx, "✓", 14, UiKit.okFg(ctx), true);
                    ok.setGravity(Gravity.CENTER);
                    ok.setBackground(UiKit.round(ctx, UiKit.okBg(ctx), 0, 0, 99));
                    row.addView(ok, new LinearLayout.LayoutParams(UiKit.dp(ctx, 28), UiKit.dp(ctx, 28)));
                }

                dayCard.addView(row);
                if (i < list.size() - 1) dayCard.addView(UiKit.divider(ctx));
            }
            root.addView(dayCard, UiKit.vParams(UiKit.dp(ctx, 12)));
        }
    }

    private static String formatUzDate(String iso) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date d = sdf.parse(iso);
            Calendar c = Calendar.getInstance();
            c.setTime(d);
            return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)] + " · " + DAYS[c.get(Calendar.DAY_OF_WEEK) - 1];
        } catch (Exception e) { return iso; }
    }

    private static String extractTime(String iso) {
        int t = iso.indexOf('T');
        if (t >= 0 && iso.length() >= t + 6) return iso.substring(t + 1, t + 6);
        int sp = iso.indexOf(' ');
        if (sp >= 0 && iso.length() >= sp + 6) return iso.substring(sp + 1, sp + 6);
        return iso.length() >= 5 ? iso.substring(0, 5) : "--:--";
    }

    private static int safeColor(String hex, int fallback) {
        if (hex == null || !hex.startsWith("#")) return fallback;
        try { return Color.parseColor(hex); } catch (Exception e) { return fallback; }
    }
}