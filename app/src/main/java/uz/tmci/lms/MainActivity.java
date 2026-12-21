package uz.tmci.lms;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String PREFS = "tmci_native_cache_v4";
    private static final String URL_DASH = "https://lms.tmci.uz/dashboard";
    private static final String URL_SCHED = "https://lms.tmci.uz/student/schedule";
    private static final String URL_COURSES = "https://lms.tmci.uz/student/my-courses";
    private static final String URL_GRADES = "https://lms.tmci.uz/student/grades";
    private static final String URL_INFO = "https://lms.tmci.uz/student/info";
    private static final String PORTAL_URL_KEY = "extra_url";
    private static final String PORTAL_RET_KEY = "extra_return_dashboard";

    private SharedPreferences prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout rootFrame;
    private ScrollView scrollView;
    private LinearLayout content;
    private FrameLayout menuOverlay;
    private final LinearLayout[] tabViews = new LinearLayout[5];
    private final TextView[] tabIcons = new TextView[5];
    private final TextView[] tabLabels = new TextView[5];
    private int activeTab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        Window w = getWindow();
        w.setStatusBarColor(UiKit.bg(this));
        w.setNavigationBarColor(UiKit.bg(this));
        if (!UiKit.isDark(this)) {
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(UiKit.bg(this));

        scrollView = new ScrollView(this);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setClipToPadding(false);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 12), UiKit.dp(this, 16), UiKit.dp(this, 108));
        scrollView.addView(content);
        rootFrame.addView(scrollView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout dock = buildDock();
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, 68));
        dlp.gravity = Gravity.BOTTOM;
        dlp.leftMargin = UiKit.dp(this, 14);
        dlp.rightMargin = UiKit.dp(this, 14);
        dlp.bottomMargin = UiKit.dp(this, 14);
        rootFrame.addView(dock, dlp);

        menuOverlay = buildBottomSheetMenu();
        menuOverlay.setVisibility(View.GONE);
        rootFrame.addView(menuOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(rootFrame);
        selectTab(0, true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (activeTab < 4) fetchTab(activeTab, false);
    }

    @Override
    public void onBackPressed() {
        if (menuOverlay != null && menuOverlay.getVisibility() == View.VISIBLE) {
            hideMenu();
            return;
        }
        if (activeTab != 0) {
            selectTab(0, true);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private LinearLayout buildDock() {
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setBackground(UiKit.round(this, UiKit.surface(this), UiKit.line(this), 1, 28));
        dock.setElevation(UiKit.dp(this, 10));
        dock.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 6), UiKit.dp(this, 8), UiKit.dp(this, 6));

        String[] icons = {"⌂", "◷", "▤", "★", "☰"};
        String[] labels = {"Asosiy", "Jadval", "Fanlar", "Baholar", "Menyu"};

        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(UiKit.dp(this, 4), UiKit.dp(this, 6), UiKit.dp(this, 4), UiKit.dp(this, 6));
            tab.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (idx == 4) showMenu();
                else selectTab(idx, true);
            });

            TextView ic = new TextView(this);
            ic.setText(icons[i]);
            ic.setTextSize(17);
            ic.setGravity(Gravity.CENTER);
            ic.setTypeface(Typeface.DEFAULT_BOLD);

            TextView lb = new TextView(this);
            lb.setText(labels[i]);
            lb.setTextSize(10.5f);
            lb.setGravity(Gravity.CENTER);
            lb.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

            tab.addView(ic);
            tab.addView(lb);
            tabViews[i] = tab;
            tabIcons[i] = ic;
            tabLabels[i] = lb;
            dock.addView(tab, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        }
        return dock;
    }

    private FrameLayout buildBottomSheetMenu() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#88000000"));
        overlay.setOnClickListener(v -> hideMenu());

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(UiKit.round(this, UiKit.surface(this), 0, 0, 28));
        sheet.setElevation(UiKit.dp(this, 20));
        sheet.setPadding(UiKit.dp(this, 18), UiKit.dp(this, 12), UiKit.dp(this, 18), UiKit.dp(this, 24));
        sheet.setClickable(true);

        // Drag handle
        View handle = new View(this);
        handle.setBackground(UiKit.round(this, UiKit.line(this), 0, 0, 99));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(UiKit.dp(this, 42), UiKit.dp(this, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = UiKit.dp(this, 14);
        sheet.addView(handle, hlp);

        TextView title = UiKit.text(this, "Menyu", 20, UiKit.ink(this), true);
        title.setPadding(UiKit.dp(this, 4), 0, 0, UiKit.dp(this, 12));
        sheet.addView(title);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        String[][] items = {
            {"◉", "Ma'lumot va Kontrakt", "Native · Profil va to'lovlar", "INFO"},
            {"◷", "Onlayn jadval", "Jonli dars jadvali", "https://lms.tmci.uz/student/schedule/online-timetable"},
            {"▤", "Shaxsiy reja", "O'quv reja va fanlar", "https://lms.tmci.uz/student/study-plan"},
            {"◫", "Akademik kalendar", "Semestr sanalari", "https://lms.tmci.uz/student/academic-calendar"},
            {"!", "E'lonlar", "Institut yangiliklari", "https://lms.tmci.uz/dashboard/announcement"},
            {"◆", "Talaba xizmatlari", "Ma'lumotnomalar", "https://lms.tmci.uz/student/certificate"},
            {"▥", "Kutubxona", "Kitoblar va manbalar", "https://lms.tmci.uz/student/books"},
            {"✓", "So'rovnomalar", "Talaba fikri", "https://lms.tmci.uz/student/evaluation"},
            {"⚙", "Sozlamalar", "Parolni o'zgartirish", "https://lms.tmci.uz/profile/password"},
            {"?", "FAQ", "Ko'p beriladigan savollar", "https://lms.tmci.uz/dashboard/faq"},
            {"↪", "Hisobni almashtirish", "Qayta kirish (Login)", "LOGIN"}
        };

        for (int i = 0; i < items.length; i++) {
            final String[] it = items[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 11), UiKit.dp(this, 10), UiKit.dp(this, 11));
            row.setBackground(UiKit.ripple(this, UiKit.round(this, UiKit.surface2(this), 0, 0, 16)));
            row.setOnClickListener(v -> {
                hideMenu();
                if ("INFO".equals(it[3])) selectTab(5, true);
                else if ("LOGIN".equals(it[3])) openPortal("https://lms.tmci.uz/auth/login", true);
                else openPortal(it[3], false);
            });

            TextView ic = UiKit.text(this, it[0], 15, UiKit.brand(this), true);
            ic.setGravity(Gravity.CENTER);
            ic.setBackground(UiKit.round(this, UiKit.brandSoft(this), 0, 0, 12));
            row.addView(ic, new LinearLayout.LayoutParams(UiKit.dp(this, 38), UiKit.dp(this, 38)));

            LinearLayout tx = new LinearLayout(this);
            tx.setOrientation(LinearLayout.VERTICAL);
            tx.setPadding(UiKit.dp(this, 12), 0, 0, 0);
            tx.addView(UiKit.text(this, it[1], 14, UiKit.ink(this), true));
            tx.addView(UiKit.text(this, it[2], 11.5f, UiKit.muted(this), false));
            row.addView(tx, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            row.addView(UiKit.text(this, "›", 20, UiKit.muted(this), true));

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = UiKit.dp(this, 6);
            list.addView(row, rlp);
        }

        sv.addView(list);
        sheet.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, 430)));

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.BOTTOM;
        slp.leftMargin = UiKit.dp(this, 10);
        slp.rightMargin = UiKit.dp(this, 10);
        slp.bottomMargin = UiKit.dp(this, 10);
        overlay.addView(sheet, slp);
        return overlay;
    }

    private void showMenu() {
        menuOverlay.setAlpha(0f);
        menuOverlay.setVisibility(View.VISIBLE);
        menuOverlay.animate().alpha(1f).setDuration(180).start();
    }

    private void hideMenu() {
        menuOverlay.animate().alpha(0f).setDuration(140)
                .withEndAction(() -> menuOverlay.setVisibility(View.GONE)).start();
    }

    private void updateDockActive(int idx) {
        for (int i = 0; i < 5; i++) {
            boolean active = (i == idx);
            tabViews[i].setBackground(active
                    ? UiKit.round(this, UiKit.brandSoft(this), 0, 0, 20)
                    : null);
            int c = active ? UiKit.brand(this) : UiKit.muted(this);
            tabIcons[i].setTextColor(c);
            tabLabels[i].setTextColor(c);
        }
    }

    private void selectTab(int idx, boolean scrollTop) {
        activeTab = idx;
        updateDockActive(idx);
        if (scrollTop) scrollView.scrollTo(0, 0);

        String cached = prefs.getString(keyForTab(idx), null);
        if (cached != null && !cached.isEmpty()) {
            renderTab(idx, cached);
        } else {
            content.removeAllViews();
            content.addView(UiKit.header(this, titleForTab(idx), "Yuklanmoqda...", () -> fetchTab(idx, true)));
            content.addView(UiKit.emptyState(this, "Ma'lumot yuklanmoqda", "Bir soniya kuting...", null, null));
        }
        fetchTab(idx, false);
    }

    private void renderTab(int idx, String html) {
        if (idx == 0) renderDashboard(html);
        else if (idx == 1) ScheduleRenderer.render(this, content, html, () -> fetchTab(1, true), u -> openPortal(u, false));
        else if (idx == 2) CoursesRenderer.render(this, content, html, () -> fetchTab(2, true), u -> openPortal(u, false));
        else if (idx == 3) GradesRenderer.render(this, content, html, () -> fetchTab(3, true), u -> openPortal(u, false));
        else if (idx == 5) InfoRenderer.render(this, content, html, () -> fetchTab(5, true), u -> openPortal(u, false));
    }

    private void renderDashboard(String html) {
        content.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        String h1 = doc.select("main#sp-main h1").text().trim();
        if (h1.isEmpty()) h1 = "Xush kelibsiz";

        // Pre-compute overall attendance % and today's class count for Hero subtitle
        int attPct = 0, todayCount = 0;
        for (Element sec : doc.select("section.sp-card")) {
            String h2 = sec.select("h2").text().trim();
            if (h2.contains("Bugun")) {
                todayCount = sec.select("div.rounded-xl").size();
            } else if (h2.contains("Davomat")) {
                attPct = computeAttendancePct(sec);
            }
        }

        // Hero Gradient Card
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setBackground(UiKit.heroBg(this, 24));
        hero.setElevation(UiKit.dp(this, 5));
        hero.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 22), UiKit.dp(this, 18), UiKit.dp(this, 22));

        LinearLayout heroLeft = new LinearLayout(this);
        heroLeft.setOrientation(LinearLayout.VERTICAL);
        heroLeft.addView(UiKit.text(this, "TMCI STUDENT PORTAL", 10.5f, Color.parseColor("#FECDD3"), true));
        TextView nameTv = UiKit.text(this, h1, 22, Color.WHITE, true);
        nameTv.setPadding(0, UiKit.dp(this, 5), 0, 0);
        nameTv.setMaxLines(2);
        heroLeft.addView(nameTv);

        String meta = "Bugun " + todayCount + " ta dars" + (attPct > 0 ? "  ·  Davomat " + attPct + "%" : "");
        TextView metaTv = UiKit.text(this, meta, 12.5f, Color.parseColor("#FFE4E6"), false);
        metaTv.setPadding(0, UiKit.dp(this, 6), 0, 0);
        heroLeft.addView(metaTv);
        hero.addView(heroLeft, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView refBtn = new TextView(this);
        refBtn.setText("↻");
        refBtn.setTextSize(19);
        refBtn.setTextColor(Color.WHITE);
        refBtn.setGravity(Gravity.CENTER);
        refBtn.setBackground(UiKit.ripple(this, UiKit.round(this, Color.parseColor("#2AFFFFFF"), 0, 0, 99)));
        refBtn.setOnClickListener(v -> fetchTab(0, true));
        hero.addView(refBtn, new LinearLayout.LayoutParams(UiKit.dp(this, 42), UiKit.dp(this, 42)));
        content.addView(hero, UiKit.vParams(UiKit.dp(this, 14)));

        for (Element sec : doc.select("section.sp-card")) {
            String h2 = sec.select("h2").text().trim();
            if (h2.contains("Davomat")) {
                LinearLayout card = UiKit.card(this, 16, 16);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);

                AttendanceRingView ring = new AttendanceRingView(this);
                ring.setPercent(computeAttendancePct(sec));
                row.addView(ring, new LinearLayout.LayoutParams(UiKit.dp(this, 96), UiKit.dp(this, 96)));

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                info.setPadding(UiKit.dp(this, 16), 0, 0, 0);
                info.addView(UiKit.text(this, "Davomat", 16, UiKit.ink(this), true));
                Elements dts = sec.select("dl dt");
                Elements dds = sec.select("dl dd");
                for (int i = 0; i < Math.min(dts.size(), dds.size()); i++) {
                    String line = dts.get(i).text().trim() + ": " + dds.get(i).text().trim();
                    TextView tv = UiKit.text(this, line, 13, UiKit.muted(this), false);
                    tv.setPadding(0, UiKit.dp(this, 3), 0, 0);
                    info.addView(tv);
                }
                row.addView(info, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(row);
                content.addView(card, UiKit.vParams(UiKit.dp(this, 12)));
            } else if (h2.contains("Bugun")) {
                LinearLayout card = UiKit.card(this, 16, 14);
                card.setOnClickListener(v -> selectTab(1, true));
                LinearLayout hRow = new LinearLayout(this);
                hRow.setOrientation(LinearLayout.HORIZONTAL);
                hRow.setGravity(Gravity.CENTER_VERTICAL);
                hRow.addView(UiKit.text(this, "Bugungi darslar", 16, UiKit.ink(this), true),
                        new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                hRow.addView(UiKit.text(this, "Hammasi ›", 12, UiKit.brand(this), true));
                card.addView(hRow);

                Elements items = sec.select("div.rounded-xl");
                if (items.isEmpty()) {
                    TextView empty = UiKit.text(this, "Bugun darslar yo'q", 13, UiKit.muted(this), false);
                    empty.setPadding(0, UiKit.dp(this, 8), 0, 0);
                    card.addView(empty);
                } else {
                    for (int i = 0; i < items.size(); i++) {
                        Element it = items.get(i);
                        String tm = it.select("p.font-mono").text().trim();
                        String sb = it.select("p.line-clamp-2").text().trim();
                        LinearLayout r = new LinearLayout(this);
                        r.setOrientation(LinearLayout.HORIZONTAL);
                        r.setGravity(Gravity.CENTER_VERTICAL);
                        r.setPadding(0, UiKit.dp(this, 10), 0, UiKit.dp(this, 10));
                        TextView tvT = UiKit.text(this, tm, 12.5f, UiKit.brand(this), true);
                        tvT.setMinWidth(UiKit.dp(this, 86));
                        r.addView(tvT);
                        TextView tvS = UiKit.text(this, sb, 13.5f, UiKit.ink(this), true);
                        tvS.setMaxLines(2);
                        r.addView(tvS, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                        card.addView(r);
                        if (i < items.size() - 1) card.addView(UiKit.divider(this));
                    }
                }
                content.addView(card, UiKit.vParams(UiKit.dp(this, 12)));
            } else if (h2.contains("Fanlarim")) {
                LinearLayout card = UiKit.card(this, 16, 14);
                card.setOnClickListener(v -> selectTab(2, true));
                LinearLayout hRow = new LinearLayout(this);
                hRow.setOrientation(LinearLayout.HORIZONTAL);
                hRow.setGravity(Gravity.CENTER_VERTICAL);
                hRow.addView(UiKit.text(this, "Fanlarim", 16, UiKit.ink(this), true),
                        new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                hRow.addView(UiKit.text(this, "Hammasi ›", 12, UiKit.brand(this), true));
                card.addView(hRow);

                Elements items = sec.select("div.rounded-2xl");
                for (int i = 0; i < Math.min(4, items.size()); i++) {
                    Element it = items.get(i);
                    String name = it.select("p.line-clamp-3").text().trim();
                    String pctStr = it.select("div.mb-1\\.5 span.font-semibold").text().trim();
                    int pct = UiKit.parsePercent(pctStr);
                    int barC = pct >= 80 ? UiKit.okFg(this) : UiKit.brand(this);

                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(0, UiKit.dp(this, 10), 0, UiKit.dp(this, 10));
                    LinearLayout top = new LinearLayout(this);
                    top.setOrientation(LinearLayout.HORIZONTAL);
                    top.setGravity(Gravity.CENTER_VERTICAL);
                    TextView nt = UiKit.text(this, name, 13.5f, UiKit.ink(this), true);
                    nt.setMaxLines(1);
                    top.addView(nt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    if (!pctStr.isEmpty()) top.addView(UiKit.badge(this, pctStr, barC, pct >= 80 ? UiKit.okBg(this) : UiKit.brandSoft(this)));
                    row.addView(top);
                    View pb = UiKit.progressBar(this, pct, barC);
                    LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, 6));
                    pblp.topMargin = UiKit.dp(this, 6);
                    row.addView(pb, pblp);
                    card.addView(row);
                    if (i < Math.min(4, items.size()) - 1) card.addView(UiKit.divider(this));
                }
                content.addView(card, UiKit.vParams(UiKit.dp(this, 12)));
            } else if (h2.contains("Kontrakt")) {
                LinearLayout card = UiKit.card(this, 16, 16);
                card.setOnClickListener(v -> selectTab(5, true));
                card.addView(UiKit.text(this, "Kontrakt", 16, UiKit.ink(this), true));
                String big = sec.select("p.text-\\[24px\\]").text().trim();
                if (!big.isEmpty()) {
                    TextView bv = UiKit.text(this, big, 22, UiKit.brand(this), true);
                    bv.setPadding(0, UiKit.dp(this, 6), 0, UiKit.dp(this, 4));
                    card.addView(bv);
                }
                String sub = sec.select("p.mt-1\\.5").text().trim();
                if (!sub.isEmpty()) card.addView(UiKit.text(this, sub, 12.5f, UiKit.muted(this), false));
                content.addView(card, UiKit.vParams(UiKit.dp(this, 12)));
            }
        }
    }

    private int computeAttendancePct(Element sec) {
        int attended = -1, missed = -1;
        Elements dts = sec.select("dl dt");
        Elements dds = sec.select("dl dd");
        for (int i = 0; i < Math.min(dts.size(), dds.size()); i++) {
            String k = dts.get(i).text().toLowerCase();
            String v = dds.get(i).text().replaceAll("[^0-9]", "");
            if (v.isEmpty()) continue;
            try {
                int num = Integer.parseInt(v);
                if (k.contains("qatnash")) attended = num;
                else if (k.contains("qoldir")) missed = num;
            } catch (Exception ignored) {}
        }
        if (attended >= 0 && missed >= 0 && (attended + missed) > 0) {
            return Math.round(attended * 100f / (attended + missed));
        }
        int fallback = UiKit.parsePercent(sec.select("p.text-\\[24px\\]").text());
        return fallback > 0 ? fallback : UiKit.parsePercent(sec.text());
    }

    private void fetchTab(int idx, boolean showToast) {
        String url = urlForTab(idx);
        String cacheKey = keyForTab(idx);
        io.execute(() -> {
            try {
                String cookie = CookieManager.getInstance().getCookie("https://lms.tmci.uz");
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(12000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 Android TMCI-LMS-App/4.1");
                if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);

                int code = conn.getResponseCode();
                String finalUrl = conn.getURL().toString();
                if (finalUrl.contains("/auth/login") || code == 401 || code == 403) {
                    ui.post(() -> openPortal("https://lms.tmci.uz/auth/login", true));
                    return;
                }

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
                br.close();
                String html = sb.toString();

                if (html.contains("g-recaptcha-response") && html.contains("name=\"password\"")) {
                    ui.post(() -> openPortal("https://lms.tmci.uz/auth/login", true));
                    return;
                }

                prefs.edit().putString(cacheKey, html).apply();
                ui.post(() -> {
                    if (activeTab == idx) renderTab(idx, html);
                });
            } catch (Exception ignored) {
                ui.post(() -> {
                    if (activeTab == idx && prefs.getString(cacheKey, null) == null) {
                        content.removeAllViews();
                        content.addView(UiKit.header(this, titleForTab(idx), "Aloqa yo'q", () -> fetchTab(idx, true)));
                        content.addView(UiKit.emptyState(this, "Internetga ulanib bo'lmadi",
                                "Qayta urinib ko'ring.",
                                "Portalda ochish", () -> openPortal(url, false)));
                    }
                });
            }
        });
    }

    private void openPortal(String url, boolean returnOnDashboard) {
        Intent i = new Intent(this, PortalActivity.class);
        i.putExtra(PORTAL_URL_KEY, url);
        i.putExtra(PORTAL_RET_KEY, returnOnDashboard);
        startActivity(i);
    }

    private String urlForTab(int idx) {
        if (idx == 1) return URL_SCHED;
        if (idx == 2) return URL_COURSES;
        if (idx == 3) return URL_GRADES;
        if (idx == 5) return URL_INFO;
        return URL_DASH;
    }

    private String keyForTab(int idx) { return "html_tab_" + idx; }

    private String titleForTab(int idx) {
        if (idx == 1) return "Dars jadvali";
        if (idx == 2) return "Mening fanlarim";
        if (idx == 3) return "Mening baholarim";
        if (idx == 5) return "Maʼlumot";
        return "Asosiy";
    }
}