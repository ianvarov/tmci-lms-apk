package uz.tmci.lms;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ScheduleRenderer {

    private static final int[] EVENT_COLORS = new int[]{
            Color.parseColor("#BE123C"),
            Color.parseColor("#D97706"),
            Color.parseColor("#2563EB"),
            Color.parseColor("#0D9488"),
            Color.parseColor("#9333EA"),
            Color.parseColor("#16A34A")
    };

    public static void render(
            Context ctx,
            LinearLayout container,
            String html,
            boolean dark,
            Runnable onRefresh
    ) {
        container.removeAllViews();
        int colorCard = dark ? Color.parseColor("#141827") : Color.WHITE;
        int colorBorder = dark ? Color.parseColor("#24293D") : Color.parseColor("#E2E8F0");
        int colorText = dark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
        int colorMuted = dark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");
        int colorSubtle = dark ? Color.parseColor("#1C2135") : Color.parseColor("#F1F5F9");

        // Header
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(ctx, 2), dp(ctx, 6), dp(ctx, 2), dp(ctx, 14));

        LinearLayout left = new LinearLayout(ctx);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("Dars jadvali");
        title.setTextColor(colorText);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(title);

        TextView sub = new TextView(ctx);
        sub.setText("Kelgusi va joriy darslar");
        sub.setTextColor(colorMuted);
        sub.setTextSize(12.5f);
        left.addView(sub);

        header.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView refresh = new TextView(ctx);
        refresh.setText("↻");
        refresh.setTextColor(colorText);
        refresh.setTextSize(20);
        refresh.setGravity(Gravity.CENTER);
        GradientDrawable rBg = new GradientDrawable();
        rBg.setShape(GradientDrawable.OVAL);
        rBg.setColor(colorCard);
        rBg.setStroke(dp(ctx, 1), colorBorder);
        refresh.setBackground(rBg);
        refresh.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            onRefresh.run();
        });
        header.addView(refresh, new LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 42)));
        container.addView(header);

        Document doc = Jsoup.parse(html);
        Element script = doc.selectFirst("script#sp-schedule-data");
        if (script == null) {
            TextView empty = new TextView(ctx);
            empty.setText("Jadval ma'lumotlari topilmadi.");
            empty.setTextColor(colorMuted);
            container.addView(empty);
            return;
        }

        try {
            JSONObject root = new JSONObject(script.html());
            String defaultDate = root.optString("defaultDate", "");
            JSONArray events = root.optJSONArray("events");
            if (events == null || events.length() == 0) return;

            Map<String, List<JSONObject>> byDate = new LinkedHashMap<>();
            for (int i = 0; i < events.length(); i++) {
                JSONObject ev = events.getJSONObject(i);
                String start = ev.optString("start", "");
                if (start.length() < 10) continue;
                String date = start.substring(0, 10);
                // Joriy kundan boshlab (va oxirgi 7 kun) ko'rsatish
                if (!defaultDate.isEmpty() && date.compareTo(defaultDate) < 0) continue;
                byDate.computeIfAbsent(date, k -> new ArrayList<>()).add(ev);
            }

            List<String> dates = new ArrayList<>(byDate.keySet());
            java.util.Collections.sort(dates);

            if (dates.isEmpty()) {
                TextView empty = new TextView(ctx);
                empty.setText("Kelgusi darslar topilmadi.");
                empty.setTextColor(colorMuted);
                empty.setPadding(0, dp(ctx, 20), 0, 0);
                container.addView(empty);
                return;
            }

            for (String date : dates) {
                boolean isToday = date.equals(defaultDate);
                LinearLayout dayCard = new LinearLayout(ctx);
                dayCard.setOrientation(LinearLayout.VERTICAL);
                dayCard.setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14));
                GradientDrawable cBg = new GradientDrawable();
                cBg.setColor(colorCard);
                cBg.setCornerRadius(dp(ctx, 20));
                cBg.setStroke(dp(ctx, isToday ? 2 : 1),
                        isToday ? Color.parseColor("#9F1239") : colorBorder);
                dayCard.setBackground(cBg);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                cLp.bottomMargin = dp(ctx, 12);

                TextView dayTitle = new TextView(ctx);
                dayTitle.setText(isToday ? ("Bugun · " + date) : date);
                dayTitle.setTextColor(isToday ? (dark ? Color.parseColor("#FB7185") : Color.parseColor("#881337")) : colorText);
                dayTitle.setTextSize(15);
                dayTitle.setTypeface(Typeface.DEFAULT_BOLD);
                dayTitle.setPadding(0, 0, 0, dp(ctx, 10));
                dayCard.addView(dayTitle);

                List<JSONObject> list = byDate.get(date);
                list.sort((a, b) -> a.optString("start").compareTo(b.optString("start")));

                for (JSONObject ev : list) {
                    String s = ev.optString("start", "");
                    String e = ev.optString("end", "");
                    String timeRange = (s.length() >= 16 && e.length() >= 16)
                            ? s.substring(11, 16) + "–" + e.substring(11, 16)
                            : "";
                    String subj = ev.optString("subject", "");
                    String type = ev.optString("type", "");
                    int colorIdx = Math.abs(ev.optInt("color", 0)) % EVENT_COLORS.length;
                    int accent = EVENT_COLORS[colorIdx];

                    JSONObject checkIn = ev.optJSONObject("check_in");
                    String statusText = ev.optBoolean("cancelled", false) ? "Bekor qilingan"
                            : (checkIn != null && checkIn.optBoolean("ok", false) ? "✓ Keldi" : "Kutilmoqda");

                    LinearLayout row = new LinearLayout(ctx);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 11));
                    GradientDrawable rItemBg = new GradientDrawable();
                    rItemBg.setColor(colorSubtle);
                    rItemBg.setCornerRadius(dp(ctx, 14));
                    row.setBackground(rItemBg);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );
                    rLp.bottomMargin = dp(ctx, 8);

                    android.view.View strip = new android.view.View(ctx);
                    GradientDrawable stripBg = new GradientDrawable();
                    stripBg.setColor(accent);
                    stripBg.setCornerRadius(dp(ctx, 4));
                    strip.setBackground(stripBg);
                    LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(dp(ctx, 4), dp(ctx, 36));
                    stripLp.rightMargin = dp(ctx, 10);
                    row.addView(strip, stripLp);

                    LinearLayout info = new LinearLayout(ctx);
                    info.setOrientation(LinearLayout.VERTICAL);

                    TextView subjTv = new TextView(ctx);
                    subjTv.setText(subj);
                    subjTv.setTextColor(colorText);
                    subjTv.setTextSize(14);
                    subjTv.setTypeface(Typeface.DEFAULT_BOLD);

                    TextView metaTv = new TextView(ctx);
                    metaTv.setText(timeRange + (type.isEmpty() ? "" : (" · " + type)));
                    metaTv.setTextColor(colorMuted);
                    metaTv.setTextSize(12);
                    metaTv.setTypeface(Typeface.MONOSPACE);

                    info.addView(subjTv);
                    info.addView(metaTv);
                    row.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                    TextView stTv = new TextView(ctx);
                    stTv.setText(statusText);
                    stTv.setTextSize(11);
                    stTv.setTypeface(Typeface.DEFAULT_BOLD);
                    stTv.setTextColor(statusText.startsWith("✓")
                            ? Color.parseColor("#16A34A")
                            : (statusText.startsWith("Bekor") ? Color.parseColor("#DC2626") : colorMuted));
                    row.addView(stTv);

                    dayCard.addView(row, rLp);
                }
                container.addView(dayCard, cLp);
            }
        } catch (Exception ignored) {
        }
    }

    private static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }
}