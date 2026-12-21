package uz.tmci.lms;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.webkit.CookieManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;

public class MainActivity extends Activity {

    private static final String BASE_URL = "https://lms.tmci.uz";
    private static final String DASHBOARD_URL = "https://lms.tmci.uz/dashboard";
    private static final String REMOTE_CSS_URL = "https://raw.githubusercontent.com/ianvarov/tmci-lms-apk/main/remote/theme.css";
    private static final int LOGIN_REQUEST = 2001;
    private static final int NOTIF_REQUEST = 2002;

    private static final String PREFS_NAME = "tmci_lms_prefs";
    private static final String KEY_CACHE_HTML = "cached_dashboard_html";
    private static final String KEY_CACHE_SCHEDULE = "cached_schedule_html";
    private static final String KEY_CACHE_GRADES = "cached_grades_html";
    private static final String KEY_CACHE_INFO = "cached_info_html";
    private static final String SCHEDULE_URL = "https://lms.tmci.uz/student/schedule";
    private static final String GRADES_URL = "https://lms.tmci.uz/student/grades";
    private static final String INFO_URL = "https://lms.tmci.uz/student/info";
    private static final String KEY_CACHE_COURSES = "cached_courses_html";
    private static final String COURSES_URL = "https://lms.tmci.uz/student/my-courses";
    private static final String KEY_OTA_CSS = "ota_css";

    private SharedPreferences prefs;
    private LinearLayout contentList;
    private ProgressBar loadingBar;
    private boolean dark;

    private int colorBg;
    private int colorCard;
    private int colorBorder;
    private int colorText;
    private int colorMuted;
    private int colorSubtle;
    private final int colorBrand = Color.parseColor("#881337");
    private final int colorBrandSoft = Color.parseColor("#2A881337");
    private final int colorAccent = Color.parseColor("#9F1239");

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        colorBg = dark ? Color.parseColor("#0B0D17") : Color.parseColor("#F1F5F9");
        colorCard = dark ? Color.parseColor("#141827") : Color.WHITE;
        colorBorder = dark ? Color.parseColor("#24293D") : Color.parseColor("#E2E8F0");
        colorText = dark ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
        colorMuted = dark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B");
        colorSubtle = dark ? Color.parseColor("#1C2135") : Color.parseColor("#F1F5F9");

        getWindow().setStatusBarColor(colorBg);
        getWindow().setNavigationBarColor(colorBg);
        if (!dark) {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIF_REQUEST);
            }
        }

        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(colorBg);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        contentList = new LinearLayout(this);
        contentList.setOrientation(LinearLayout.VERTICAL);
        contentList.setPadding(dp(16), dp(14), dp(16), dp(98));
        scroll.addView(contentList);

        root.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        loadingBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loadingBar.setIndeterminate(true);
        loadingBar.setVisibility(View.GONE);
        root.addView(loadingBar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(3),
                Gravity.TOP
        ));

        // Floating Native Bottom Dock
        LinearLayout dock = buildBottomDock();
        FrameLayout.LayoutParams dockParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(62),
                Gravity.BOTTOM
        );
        dockParams.setMargins(dp(14), 0, dp(14), dp(12));
        root.addView(dock, dockParams);

        setContentView(root);

        // 1. Show cached dashboard instantly (0.05s)
        String cached = prefs.getString(KEY_CACHE_HTML, "");
        if (!cached.isEmpty()) {
            renderDashboard(cached);
        } else {
            renderEmptyLoading();
        }

        // 2. Refresh live data + remote CSS in background
        fetchOtaCssAsync();
        fetchDashboardAsync();
    }

    private LinearLayout buildBottomDock() {
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setElevation(dp(10));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? Color.parseColor("#E6141827") : Color.parseColor("#F5FFFFFF"));
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), colorBorder);
        dock.setBackground(bg);
        dock.setPadding(dp(8), dp(4), dp(8), dp(4));

        dock.addView(dockTab("⌂", "Asosiy", true, v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            fetchDashboardAsync();
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        dock.addView(dockTab("◫", "Jadval", false, v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            showNativeScheduleTab();
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        dock.addView(dockTab("▤", "Fanlar", false, v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            showNativeCoursesTab();
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        dock.addView(dockTab("↗", "Baholar", false, v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            showNativeGradesTab();
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        dock.addView(dockTab("⊞", "Menyu", false, v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            showMenuDialog();
        }), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        return dock;
    }

    private LinearLayout dockTab(String symbol, String label, boolean active, View.OnClickListener click) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setOnClickListener(click);

        TextView icon = new TextView(this);
        icon.setText(symbol);
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        icon.setGravity(Gravity.CENTER);
        icon.setTextColor(active ? (dark ? Color.parseColor("#FB7185") : colorBrand) : colorMuted);

        if (active) {
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(dark ? Color.parseColor("#3D881337") : Color.parseColor("#FFE4E6"));
            pill.setCornerRadius(dp(14));
            icon.setBackground(pill);
            icon.setPadding(dp(14), dp(2), dp(14), dp(2));
        }

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        text.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        text.setTextColor(active ? (dark ? Color.parseColor("#FB7185") : colorBrand) : colorMuted);
        text.setPadding(0, dp(2), 0, 0);

        item.addView(icon);
        item.addView(text);
        return item;
    }

    private void showMenuDialog() {
        String[] labels = new String[]{
                "Onlayn jadval",
                "Individual shaxsiy reja",
                "Akademik kalendar",
                "E'lonlar",
                "Talaba xizmatlari",
                "Kutubxona",
                "Ma'lumot / To'lov",
                "So‘rovnomalar",
                "Sozlamalar",
                "Qayta kirish (Login)"
        };
        String[] urls = new String[]{
                "https://lms.tmci.uz/student/schedule/online-timetable",
                "https://lms.tmci.uz/student/study-plan",
                "https://lms.tmci.uz/student/academic-calendar",
                "https://lms.tmci.uz/dashboard/announcement",
                "https://lms.tmci.uz/student/certificate",
                "https://lms.tmci.uz/student/books",
                "https://lms.tmci.uz/student/info",
                "https://lms.tmci.uz/student/evaluation",
                "https://lms.tmci.uz/profile/password",
                "https://lms.tmci.uz/login"
        };

        new AlertDialog.Builder(this)
                .setTitle("TMCI LMS — Bo'limlar")
                .setItems(labels, (d, which) -> { if (urls[which].endsWith("/student/info")) showNativeInfoTab(); else openPortal(urls[which], which == urls.length - 1); })
                .setNegativeButton("Yopish", null)
                .show();
    }

    private void openPortal(String url, boolean returnOnDashboard) {
        Intent i = new Intent(this, PortalActivity.class);
        i.putExtra(PortalActivity.EXTRA_URL, url);
        i.putExtra(PortalActivity.EXTRA_RETURN_ON_DASHBOARD, returnOnDashboard);
        startActivityForResult(i, LOGIN_REQUEST);
    }

    private void fetchOtaCssAsync() {
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(REMOTE_CSS_URL + "?t=" + System.currentTimeMillis()).openConnection();
                c.setConnectTimeout(4000);
                c.setReadTimeout(4000);
                if (c.getResponseCode() != 200) return;
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
                br.close();
                if (sb.length() > 20) prefs.edit().putString(KEY_OTA_CSS, sb.toString()).apply();
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
        }).start();
    }

    private void fetchDashboardAsync() {
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            String cookies = CookieManager.getInstance().getCookie(BASE_URL);
            if (cookies == null || cookies.isEmpty()) {
                handler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    openPortal(DASHBOARD_URL, true);
                });
                return;
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(DASHBOARD_URL).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Cookie", cookies);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TMCI-Native/3.0");

                String finalUrl = conn.getURL().toString();
                int code = conn.getResponseCode();
                if (code == 200) {
                    String setCookie = conn.getHeaderField("Set-Cookie");
                    if (setCookie != null) {
                        CookieManager.getInstance().setCookie(BASE_URL, setCookie);
                        CookieManager.getInstance().flush();
                    }
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    br.close();
                    String html = sb.toString();

                    if (finalUrl.contains("/login") || html.contains("name=\"password\"")) {
                        handler.post(() -> {
                            loadingBar.setVisibility(View.GONE);
                            openPortal(DASHBOARD_URL, true);
                        });
                        return;
                    }

                    prefs.edit().putString(KEY_CACHE_HTML, html).apply();
                    handler.post(() -> {
                        loadingBar.setVisibility(View.GONE);
                        renderDashboard(html);
                    });
                } else {
                    handler.post(() -> loadingBar.setVisibility(View.GONE));
                }
            } catch (Exception e) {
                handler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    if (prefs.getString(KEY_CACHE_HTML, "").isEmpty()) {
                        Toast.makeText(this, "Internet aloqasini tekshiring", Toast.LENGTH_SHORT).show();
                    }
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void renderEmptyLoading() {
        contentList.removeAllViews();
        LinearLayout card = makeCard();
        TextView t = new TextView(this);
        t.setText("Ma'lumotlar yuklanmoqda...");
        t.setTextColor(colorMuted);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(24), 0, dp(24));
        card.addView(t);
        contentList.addView(card);
    }

    private void renderDashboard(String html) {
        Document doc = Jsoup.parse(html);
        contentList.removeAllViews();

        // 1. HEADER (Greeting + Avatar + Refresh)
        Element h1 = doc.selectFirst("main#sp-main h1, h1");
        String greeting = h1 != null ? h1.text() : "TMCI LMS";
        Element subEl = (h1 != null && h1.parent() != null) ? h1.parent().selectFirst("p") : null;
        String subText = subEl != null ? subEl.text() : "";

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(2), dp(6), dp(2), dp(14));

        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);

        TextView greetTv = new TextView(this);
        greetTv.setText(greeting);
        greetTv.setTextColor(colorText);
        greetTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        greetTv.setTypeface(Typeface.DEFAULT_BOLD);
        leftCol.addView(greetTv);

        if (!subText.isEmpty()) {
            TextView subTv = new TextView(this);
            subTv.setText(subText);
            subTv.setTextColor(colorMuted);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            subTv.setPadding(0, dp(3), 0, 0);
            leftCol.addView(subTv);
        }
        header.addView(leftCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView refreshBtn = new TextView(this);
        refreshBtn.setText("↻");
        refreshBtn.setTextColor(dark ? Color.WHITE : colorText);
        refreshBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        refreshBtn.setGravity(Gravity.CENTER);
        GradientDrawable rBg = new GradientDrawable();
        rBg.setShape(GradientDrawable.OVAL);
        rBg.setColor(colorCard);
        rBg.setStroke(dp(1), colorBorder);
        refreshBtn.setBackground(rBg);
        refreshBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            fetchDashboardAsync();
        });
        header.addView(refreshBtn, new LinearLayout.LayoutParams(dp(42), dp(42)));
        contentList.addView(header);

        // 2. ATTENDANCE CARD (Real native Canvas ring!)
        Element attSection = findSection(doc, "Davomat");
        if (attSection != null) {
            LinearLayout card = makeCard();
            card.addView(cardTitle("Davomat", null, null));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            int attPct = parseInt(attSection.text().replaceAll(".*?(\\d{1,3})%.*", "$1"), 0);
            AttendanceRingView ring = new AttendanceRingView(this);
            ring.setData(attPct, dark);
            LinearLayout.LayoutParams ringLp = new LinearLayout.LayoutParams(dp(106), dp(106));
            ringLp.rightMargin = dp(18);
            row.addView(ring, ringLp);

            LinearLayout stats = new LinearLayout(this);
            stats.setOrientation(LinearLayout.VERTICAL);

            Element statusEl = attSection.selectFirst("p.text-success, p.text-warning, p.text-urgent");
            if (statusEl != null) {
                TextView st = new TextView(this);
                st.setText(statusEl.text());
                st.setTextColor(attPct >= 80 ? Color.parseColor("#16A34A") : Color.parseColor("#D97706"));
                st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                st.setTypeface(Typeface.DEFAULT_BOLD);
                st.setPadding(0, 0, 0, dp(8));
                stats.addView(st);
            }

            Elements dts = attSection.select("dl dt");
            Elements dds = attSection.select("dl dd");
            for (int i = 0; i < Math.min(dts.size(), dds.size()); i++) {
                LinearLayout statRow = new LinearLayout(this);
                statRow.setOrientation(LinearLayout.HORIZONTAL);
                statRow.setPadding(0, dp(3), 0, dp(3));

                String dtText = dts.get(i).text();
                String ddText = dds.get(i).text();

                TextView dot = new TextView(this);
                dot.setText("● ");
                dot.setTextSize(11);
                dot.setTextColor(i == 0 ? Color.parseColor("#16A34A") : Color.parseColor("#DC2626"));

                TextView label = new TextView(this);
                label.setText(dtText);
                label.setTextColor(colorMuted);
                label.setTextSize(13.5f);

                TextView val = new TextView(this);
                val.setText(ddText);
                val.setTextColor(colorText);
                val.setTextSize(14);
                val.setTypeface(Typeface.DEFAULT_BOLD);

                statRow.addView(dot);
                statRow.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                statRow.addView(val);
                stats.addView(statRow);
            }

            row.addView(stats, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(row);
            contentList.addView(card);
        }

        // 3. TODAY'S CLASSES CARD
        Element todaySection = findSection(doc, "Bugun");
        if (todaySection != null) {
            LinearLayout card = makeCard();
            Element secTitle = todaySection.selectFirst("h2");
            card.addView(cardTitle(
                    secTitle != null ? secTitle.text() : "Bugun",
                    "To'liq jadval ›",
                    v -> openPortal("https://lms.tmci.uz/student/schedule", false)
            ));

            Elements rows = todaySection.select("div.rounded-xl");
            for (Element r : rows) {
                Element timeEl = r.selectFirst("p.font-mono");
                Element subjEl = r.selectFirst("p.line-clamp-2");
                if (subjEl == null) continue;

                String time = timeEl != null ? timeEl.text().trim() : "";
                String subj = subjEl.text().trim();

                // Schedule 15-min notification automatically
                String startOnly = time.split("[–-]")[0].trim();
                if (startOnly.matches("\\d{1,2}:\\d{2}")) {
                    scheduleClassReminder(startOnly, subj);
                }

                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.HORIZONTAL);
                item.setGravity(Gravity.CENTER_VERTICAL);
                item.setPadding(dp(12), dp(12), dp(12), dp(12));
                GradientDrawable itemBg = new GradientDrawable();
                itemBg.setColor(colorSubtle);
                itemBg.setCornerRadius(dp(14));
                item.setBackground(itemBg);
                LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                itemLp.bottomMargin = dp(8);

                TextView timeTv = new TextView(this);
                timeTv.setText(time);
                timeTv.setTextColor(dark ? Color.parseColor("#FB7185") : colorBrand);
                timeTv.setTextSize(12.5f);
                timeTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                item.addView(timeTv, new LinearLayout.LayoutParams(dp(84), LinearLayout.LayoutParams.WRAP_CONTENT));

                TextView subjTv = new TextView(this);
                subjTv.setText(subj);
                subjTv.setTextColor(colorText);
                subjTv.setTextSize(14);
                subjTv.setTypeface(Typeface.DEFAULT_BOLD);
                item.addView(subjTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                card.addView(item, itemLp);
            }
            contentList.addView(card);
        }

        // 4. MY COURSES CARD
        Element coursesSection = findSection(doc, "Fanlarim");
        if (coursesSection != null) {
            LinearLayout card = makeCard();
            card.addView(cardTitle("Fanlarim", "Barchasi ›",
                    v -> openPortal("https://lms.tmci.uz/student/my-courses", false)));

            Elements cCards = coursesSection.select("div.rounded-2xl");
            for (Element c : cCards) {
                Element nameEl = c.selectFirst("p.line-clamp-3");
                if (nameEl == null) continue;
                String name = nameEl.text().trim();
                Element chipEl = c.selectFirst("span.sp-chip");
                String chip = chipEl != null ? chipEl.text().trim() : "";
                Element pctEl = c.selectFirst("div.mb-1\\.5 span.font-semibold");
                int pct = pctEl != null ? parseInt(pctEl.text().replaceAll("[^0-9]", ""), 0) : 0;

                LinearLayout box = new LinearLayout(this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setPadding(dp(14), dp(12), dp(14), dp(12));
                GradientDrawable bBg = new GradientDrawable();
                bBg.setColor(colorSubtle);
                bBg.setCornerRadius(dp(16));
                box.setBackground(bBg);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                bLp.bottomMargin = dp(8);

                LinearLayout topRow = new LinearLayout(this);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView nameTv = new TextView(this);
                nameTv.setText(name);
                nameTv.setTextColor(colorText);
                nameTv.setTextSize(14);
                nameTv.setTypeface(Typeface.DEFAULT_BOLD);
                topRow.addView(nameTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                TextView pctTv = new TextView(this);
                pctTv.setText(pct + "%");
                pctTv.setTextColor(dark ? Color.parseColor("#FB7185") : colorBrand);
                pctTv.setTextSize(13);
                pctTv.setTypeface(Typeface.DEFAULT_BOLD);
                topRow.addView(pctTv);

                box.addView(topRow);

                if (!chip.isEmpty()) {
                    TextView chipTv = new TextView(this);
                    chipTv.setText(chip);
                    chipTv.setTextColor(Color.parseColor("#E11D48"));
                    chipTv.setTextSize(11.5f);
                    chipTv.setPadding(0, dp(3), 0, dp(6));
                    box.addView(chipTv);
                }

                ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                pb.setMax(100);
                pb.setProgress(pct);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    pb.setProgressTintList(android.content.res.ColorStateList.valueOf(colorAccent));
                }
                box.addView(pb, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(5)));

                card.addView(box, bLp);
            }
            contentList.addView(card);
        }

        // 5. CONTRACT CARD
        Element contractSection = findSection(doc, "Kontrakt");
        if (contractSection != null) {
            LinearLayout card = makeCard();
            Element tEl = contractSection.selectFirst("h2");
            Element chipEl = contractSection.selectFirst("span.sp-chip");
            card.addView(cardTitle(
                    tEl != null ? tEl.text() : "Kontrakt",
                    chipEl != null ? chipEl.text() : null,
                    v -> openPortal("https://lms.tmci.uz/student/info", false)
            ));

            Element totalEl = contractSection.selectFirst("p.text-\\[24px\\]");
            if (totalEl != null) {
                TextView totalTv = new TextView(this);
                totalTv.setText(totalEl.text());
                totalTv.setTextColor(colorText);
                totalTv.setTextSize(22);
                totalTv.setTypeface(Typeface.DEFAULT_BOLD);
                card.addView(totalTv);
            }

            Elements moneyEls = contractSection.select("div.grid.grid-cols-2 p.font-mono");
            if (moneyEls.size() >= 2) {
                LinearLayout grid = new LinearLayout(this);
                grid.setOrientation(LinearLayout.HORIZONTAL);
                grid.setPadding(0, dp(10), 0, dp(10));

                grid.addView(moneyBox("To'langan", moneyEls.get(0).text(), colorText),
                        new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                View spacer = new View(this);
                grid.addView(spacer, new LinearLayout.LayoutParams(dp(8), dp(1)));
                grid.addView(moneyBox("Qoldiq", moneyEls.get(1).text(), Color.parseColor("#E11D48")),
                        new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(grid);
            }

            Element pctText = contractSection.selectFirst("p.mt-1\\.5");
            if (pctText != null) {
                int p = parseInt(pctText.text().replaceAll("[^0-9]", ""), 0);
                ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                pb.setMax(100);
                pb.setProgress(p);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    pb.setProgressTintList(android.content.res.ColorStateList.valueOf(colorAccent));
                }
                card.addView(pb, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)));

                TextView pTv = new TextView(this);
                pTv.setText(pctText.text());
                pTv.setTextColor(colorMuted);
                pTv.setTextSize(12);
                pTv.setPadding(0, dp(4), 0, 0);
                card.addView(pTv);
            }

            contentList.addView(card);
        }
    }

    private LinearLayout moneyBox(String label, String amount, int amountColor) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colorSubtle);
        bg.setCornerRadius(dp(12));
        b.setBackground(bg);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(colorMuted);
        l.setTextSize(11.5f);

        TextView a = new TextView(this);
        a.setText(amount);
        a.setTextColor(amountColor);
        a.setTextSize(14);
        a.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        b.addView(l);
        b.addView(a);
        return b;
    }

    private Element findSection(Document doc, String keyword) {
        for (Element sec : doc.select("section.sp-card")) {
            Element h2 = sec.selectFirst("h2");
            if (h2 != null && h2.text().toLowerCase().contains(keyword.toLowerCase())) {
                return sec;
            }
        }
        return null;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(colorCard);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), colorBorder);
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout cardTitle(String title, String actionText, View.OnClickListener action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 0, 0, dp(12));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(colorText);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (actionText != null && !actionText.isEmpty()) {
            TextView a = new TextView(this);
            a.setText(actionText);
            a.setTextColor(dark ? Color.parseColor("#FB7185") : colorBrand);
            a.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            a.setTypeface(Typeface.DEFAULT_BOLD);
            if (action != null) a.setOnClickListener(action);
            row.addView(a);
        }
        return row;
    }

    private void scheduleClassReminder(String timeStr, String title) {
        try {
            String[] p = timeStr.split(":");
            int hour = Integer.parseInt(p[0]);
            int min = Integer.parseInt(p[1]);
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, hour);
            cal.set(Calendar.MINUTE, min);
            cal.set(Calendar.SECOND, 0);
            long triggerAt = cal.getTimeInMillis() - (15 * 60 * 1000L);
            if (triggerAt <= System.currentTimeMillis()) return;

            int id = hour * 60 + min;
            Intent intent = new Intent(this, ClassReminderReceiver.class);
            intent.putExtra(ClassReminderReceiver.EXTRA_TITLE, title);
            intent.putExtra(ClassReminderReceiver.EXTRA_TIME, timeStr);
            intent.putExtra(ClassReminderReceiver.EXTRA_ID, id);
            PendingIntent pi = PendingIntent.getBroadcast(
                    this, id, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (am != null) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        } catch (Exception ignored) {
        }
    }

    private int parseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == LOGIN_REQUEST && resultCode == RESULT_OK) {
            fetchDashboardAsync();
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void showNativeCoursesTab() {
        String cached = prefs.getString(KEY_CACHE_COURSES, "");
        if (!cached.isEmpty()) {
            CoursesRenderer.render(this, contentList, cached, dark,
                    url -> openPortal(url, false), this::fetchCoursesAsync);
        } else {
            renderEmptyLoading();
        }
        fetchCoursesAsync();
    }

    private void fetchCoursesAsync() {
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            String cookies = CookieManager.getInstance().getCookie(BASE_URL);
            if (cookies == null || cookies.isEmpty()) {
                handler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    openPortal(COURSES_URL, false);
                });
                return;
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(COURSES_URL).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Cookie", cookies);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TMCI-Native/3.1");
                if (conn.getResponseCode() == 200) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    br.close();
                    String html = sb.toString();
                    prefs.edit().putString(KEY_CACHE_COURSES, html).apply();
                    handler.post(() -> {
                        loadingBar.setVisibility(View.GONE);
                        CoursesRenderer.render(this, contentList, html, dark,
                                url -> openPortal(url, false), this::fetchCoursesAsync);
                    });
                } else {
                    handler.post(() -> loadingBar.setVisibility(View.GONE));
                }
            } catch (Exception e) {
                handler.post(() -> loadingBar.setVisibility(View.GONE));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void showNativeScheduleTab() {
        String cached = prefs.getString(KEY_CACHE_SCHEDULE, "");
        if (!cached.isEmpty()) {
            ScheduleRenderer.render(this, contentList, cached, dark, this::fetchScheduleAsync);
        } else {
            renderEmptyLoading();
        }
        fetchScheduleAsync();
    }

    private void showNativeGradesTab() {
        String cached = prefs.getString(KEY_CACHE_GRADES, "");
        if (!cached.isEmpty()) {
            GradesRenderer.render(this, contentList, cached, dark, this::fetchGradesAsync);
        } else {
            renderEmptyLoading();
        }
        fetchGradesAsync();
    }

    private void showNativeInfoTab() {
        String cached = prefs.getString(KEY_CACHE_INFO, "");
        if (!cached.isEmpty()) {
            InfoRenderer.render(this, contentList, cached, dark, url -> openPortal(url, false), this::fetchInfoAsync);
        } else {
            renderEmptyLoading();
        }
        fetchInfoAsync();
    }

    private void fetchSimplePage(String url, String cacheKey, java.util.function.Consumer<String> onHtml) {
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            String cookies = CookieManager.getInstance().getCookie(BASE_URL);
            if (cookies == null || cookies.isEmpty()) {
                handler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    openPortal(url, false);
                });
                return;
            }
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Cookie", cookies);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TMCI-Native/3.2");
                if (conn.getResponseCode() == 200) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    br.close();
                    String html = sb.toString();
                    prefs.edit().putString(cacheKey, html).apply();
                    handler.post(() -> {
                        loadingBar.setVisibility(View.GONE);
                        onHtml.accept(html);
                    });
                } else {
                    handler.post(() -> loadingBar.setVisibility(View.GONE));
                }
            } catch (Exception e) {
                handler.post(() -> loadingBar.setVisibility(View.GONE));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void fetchScheduleAsync() {
        fetchSimplePage(SCHEDULE_URL, KEY_CACHE_SCHEDULE,
                html -> ScheduleRenderer.render(this, contentList, html, dark, this::fetchScheduleAsync));
    }

    private void fetchGradesAsync() {
        fetchSimplePage(GRADES_URL, KEY_CACHE_GRADES,
                html -> GradesRenderer.render(this, contentList, html, dark, this::fetchGradesAsync));
    }

    private void fetchInfoAsync() {
        fetchSimplePage(INFO_URL, KEY_CACHE_INFO,
                html -> InfoRenderer.render(this, contentList, html, dark, url -> openPortal(url, false), this::fetchInfoAsync));
    }
}