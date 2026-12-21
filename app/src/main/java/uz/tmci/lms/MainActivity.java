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
import android.widget.ImageView;
import android.widget.HorizontalScrollView;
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
    private static final String PREFS = "tmci_native_cache_v5";
    private static final String URL_DASH = "https://lms.tmci.uz/dashboard";
    private static final String URL_SCHED = "https://lms.tmci.uz/student/schedule";
    private static final String URL_COURSES = "https://lms.tmci.uz/student/my-courses";
    private static final String URL_GRADES = "https://lms.tmci.uz/student/grades";
    private static final String URL_INFO = "https://lms.tmci.uz/student/info";
    private static final String URL_PLAN = "https://lms.tmci.uz/student/study-plan";
    private static final String URL_BOOKS = "https://lms.tmci.uz/student/books";
    private static final String URL_ANN = "https://lms.tmci.uz/dashboard/announcement";
    private static final String URL_ONLINE = "https://lms.tmci.uz/student/schedule/online-timetable";
    private static final String URL_ACAL = "https://lms.tmci.uz/student/academic-calendar";
    private static final String URL_EVAL = "https://lms.tmci.uz/student/evaluation";
    private static final String URL_FAQ = "https://lms.tmci.uz/dashboard/faq";
    private static final String PORTAL_URL_KEY = "extra_url";
    private static final String PORTAL_RET_KEY = "extra_return_dashboard";

    private SharedPreferences prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private ScrollView scrollView;
    private LinearLayout content;
    private FrameLayout menuOverlay;
    private final LinearLayout[] tabViews = new LinearLayout[5];
    private final ImageView[] tabIcons = new ImageView[5];
    private final View[] tabDots = new View[5];
    private int activeTab = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        Window w = getWindow();
        w.setStatusBarColor(UiKit.bg(this));
        w.setNavigationBarColor(UiKit.bg(this));
        w.getDecorView().setSystemUiVisibility(0); // crisp white icons on obsidian bg

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(UiKit.bg(this));

        scrollView = new ScrollView(this);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setClipToPadding(false);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 10), UiKit.dp(this, 16), UiKit.dp(this, 108));
        scrollView.addView(content);
        frame.addView(scrollView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout dock = buildDock();
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, 64));
        dlp.gravity = Gravity.BOTTOM;
        dlp.leftMargin = UiKit.dp(this, 18);
        dlp.rightMargin = UiKit.dp(this, 18);
        dlp.bottomMargin = UiKit.dp(this, 16);
        frame.addView(dock, dlp);

        menuOverlay = buildGridMenu();
        menuOverlay.setVisibility(View.GONE);
        frame.addView(menuOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(frame);
        selectTab(0, true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (activeTab < 4) fetchTab(activeTab);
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
        dock.setBackground(UiKit.round(this, UiKit.dockBg(this), UiKit.line(this), 1, 99));
        dock.setElevation(UiKit.dp(this, 14));
        dock.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 6), UiKit.dp(this, 10), UiKit.dp(this, 6));

        int[] icons = {R.drawable.ic_home, R.drawable.ic_calendar, R.drawable.ic_book, R.drawable.ic_award, R.drawable.ic_grid};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (idx == 4) showMenu();
                else selectTab(idx, true);
            });

            ImageView ic = UiKit.icon(this, icons[i], 22, UiKit.muted(this));
            tab.addView(ic);

            View dot = new View(this);
            dot.setBackground(UiKit.round(this, UiKit.brand(this), 0, 0, 99));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(UiKit.dp(this, 18), UiKit.dp(this, 3));
            dlp.topMargin = UiKit.dp(this, 4);
            tab.addView(dot, dlp);

            tabViews[i] = tab;
            tabIcons[i] = ic;
            tabDots[i] = dot;
            dock.addView(tab, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        }
        return dock;
    }

    private void updateDock(int idx) {
        for (int i = 0; i < 5; i++) {
            boolean active = (i == idx);
            tabIcons[i].setColorFilter(active ? UiKit.brand(this) : UiKit.muted(this));
            tabDots[i].setVisibility(active ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private FrameLayout buildGridMenu() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#B8000000"));
        overlay.setOnClickListener(v -> hideMenu());

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(UiKit.round(this, UiKit.surface(this), UiKit.line(this), 1, 28));
        sheet.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 12), UiKit.dp(this, 16), UiKit.dp(this, 20));
        sheet.setClickable(true);

        View handle = new View(this);
        handle.setBackground(UiKit.round(this, UiKit.line(this), 0, 0, 99));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(UiKit.dp(this, 42), UiKit.dp(this, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = UiKit.dp(this, 14);
        sheet.addView(handle, hlp);

        TextView head = UiKit.text(this, "Tezkor bo'limlar", 18, UiKit.ink(this), true);
        head.setPadding(UiKit.dp(this, 4), 0, 0, UiKit.dp(this, 12));
        sheet.addView(head);

        String[][] tiles = {
            {"user", "Profil / ID", "TAB:5"},
            {"clock", "Onlayn jadval", "TAB:9"},
            {"file", "Shaxsiy reja", "TAB:6"},
            {"calendar", "Kalendar", "TAB:10"},
            {"bell", "E'lonlar", "TAB:8"},
            {"award", "Xizmatlar", "https://lms.tmci.uz/student/certificate"},
            {"book", "Kutubxona", "TAB:7"},
            {"check", "So'rovnoma", "TAB:11"},
            {"settings", "Parol", "https://lms.tmci.uz/profile/password"},
            {"logout", "Qayta kirish", "LOGIN"}
        };

        for (int i = 0; i < tiles.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(menuTile(tiles[i]), tileLp(8));
            if (i + 1 < tiles.length) row.addView(menuTile(tiles[i + 1]), tileLp(0));
            sheet.addView(row, UiKit.vParams(UiKit.dp(this, 8)));
        }

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        slp.gravity = Gravity.BOTTOM;
        slp.leftMargin = UiKit.dp(this, 12);
        slp.rightMargin = UiKit.dp(this, 12);
        slp.bottomMargin = UiKit.dp(this, 12);
        overlay.addView(sheet, slp);
        return overlay;
    }

    private LinearLayout menuTile(String[] it) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.HORIZONTAL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 13), UiKit.dp(this, 12), UiKit.dp(this, 13));
        t.setBackground(UiKit.ripple(this, UiKit.round(this, UiKit.surface2(this), UiKit.line(this), 1, 16)));
        t.setOnClickListener(v -> {
            hideMenu();
            if (it[2].startsWith("TAB:")) selectTab(Integer.parseInt(it[2].substring(4)), true);
            else if ("LOGIN".equals(it[2])) openPortal("https://lms.tmci.uz/auth/login", true);
            else openPortal(it[2], false);
        });
        int iconRes = getResources().getIdentifier("ic_" + it[0], "drawable", getPackageName());
        FrameLayout box = new FrameLayout(this);
        box.setBackground(UiKit.round(this, UiKit.brandSoft(this), 0, 0, 10));
        box.addView(UiKit.icon(this, iconRes != 0 ? iconRes : R.drawable.ic_grid, 17, UiKit.brand(this)),
                new FrameLayout.LayoutParams(UiKit.dp(this, 17), UiKit.dp(this, 17), Gravity.CENTER));
        t.addView(box, new LinearLayout.LayoutParams(UiKit.dp(this, 34), UiKit.dp(this, 34)));
        TextView lb = UiKit.text(this, it[1], 13, UiKit.ink(this), true);
        lb.setPadding(UiKit.dp(this, 10), 0, 0, 0);
        lb.setMaxLines(1);
        t.addView(lb);
        return t;
    }

    private LinearLayout.LayoutParams tileLp(int rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = UiKit.dp(this, rightDp);
        return lp;
    }

    private void showMenu() {
        menuOverlay.setAlpha(0f);
        menuOverlay.setElevation(UiKit.dp(this, 48));
        menuOverlay.bringToFront();
        menuOverlay.setVisibility(View.VISIBLE);
        menuOverlay.animate().alpha(1f).setDuration(180).start();
    }

    private void hideMenu() {
        menuOverlay.animate().alpha(0f).setDuration(130)
                .withEndAction(() -> menuOverlay.setVisibility(View.GONE)).start();
    }

    private void selectTab(int idx, boolean scrollTop) {
        activeTab = idx;
        updateDock(idx);
        if (scrollTop) scrollView.scrollTo(0, 0);
        String cached = prefs.getString("tab_" + idx, null);
        if (cached != null && !cached.isEmpty()) renderTab(idx, cached);
        else {
            content.removeAllViews();
            content.addView(UiKit.header(this, titleOf(idx), "Yuklanmoqda...", () -> fetchTab(idx)));
        }
        fetchTab(idx);
    }

    private void renderTab(int idx, String html) {
        if (idx == 0) renderDashboard(html);
        else if (idx == 1) ScheduleRenderer.render(this, content, html, () -> fetchTab(1), u -> openPortal(u, false));
        else if (idx == 2) CoursesRenderer.render(this, content, html, () -> fetchTab(2), u -> openPortal(u, false));
        else if (idx == 3) GradesRenderer.render(this, content, html, () -> fetchTab(3), u -> openPortal(u, false));
        else if (idx == 5) InfoRenderer.render(this, content, html, () -> fetchTab(5), u -> openPortal(u, false));
        else if (idx == 6) StudyPlanRenderer.render(this, content, html, () -> fetchTab(6), u -> openPortal(u, false));
        else if (idx == 7) BooksRenderer.render(this, content, html, () -> fetchTab(7), u -> openPortal(u, false));
        else if (idx == 8) SecondaryRenderer.render(this, content, "E'lonlar", "Institut yangiliklari", URL_ANN, html, () -> fetchTab(8), u -> openPortal(u, false));
        else if (idx == 9) SecondaryRenderer.render(this, content, "Onlayn jadval", "Masofaviy darslar", URL_ONLINE, html, () -> fetchTab(9), u -> openPortal(u, false));
        else if (idx == 10) SecondaryRenderer.render(this, content, "Kalendar", "Akademik kalendar", URL_ACAL, html, () -> fetchTab(10), u -> openPortal(u, false));
        else if (idx == 11) SecondaryRenderer.render(this, content, "So'rovnomalar", "Talaba baholashlari", URL_EVAL, html, () -> fetchTab(11), u -> openPortal(u, false));
        else if (idx == 12) SecondaryRenderer.render(this, content, "FAQ", "Savol-javoblar", URL_FAQ, html, () -> fetchTab(12), u -> openPortal(u, false));
    }

    private void renderDashboard(String html) {
        content.removeAllViews();
        Document doc = Jsoup.parse(html, "https://lms.tmci.uz/");
        String greeting = doc.select("main#sp-main h1").text().trim();
        if (greeting.isEmpty()) greeting = "Xush kelibsiz";

        int attPct = 0, attended = 0, missed = 0;
        Elements todayItems = new Elements();
        Elements courseItems = new Elements();
        String contractMain = "";

        for (Element sec : doc.select("section.sp-card")) {
            String h2 = sec.select("h2").text().trim();
            if (h2.contains("Davomat")) {
                int[] pair = parseAttPair(sec);
                attended = pair[0]; missed = pair[1];
                attPct = (attended + missed) > 0 ? Math.round(attended * 100f / (attended + missed))
                        : UiKit.parsePercent(sec.select("p.text-\\[24px\\]").text());
            } else if (h2.contains("Bugun")) {
                todayItems = sec.select("div.rounded-xl");
            } else if (h2.contains("Fanlarim")) {
                courseItems = sec.select("div.rounded-2xl");
            } else if (h2.contains("Kontrakt")) {
                contractMain = sec.select("p.text-\\[24px\\]").text().trim();
            }
        }

        // Minimalist Header (NO giant banner box!)
        content.addView(UiKit.header(this, greeting, "TMCI OBSIDIAN PORTAL", () -> fetchTab(0)));

        // 2-Column Bento Grid: Attendance Ring + Stacked KPI tiles
        LinearLayout bento = new LinearLayout(this);
        bento.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout attCard = UiKit.card(this, 12, 14);
        attCard.setGravity(Gravity.CENTER);
        AttendanceRingView ring = new AttendanceRingView(this);
        ring.setPercent(attPct);
        attCard.addView(ring, new LinearLayout.LayoutParams(UiKit.dp(this, 108), UiKit.dp(this, 108)));
        TextView attMeta = UiKit.text(this, attended + " bor · " + missed + " yo'q", 11, UiKit.muted(this), true);
        attMeta.setPadding(0, UiKit.dp(this, 4), 0, 0);
        attCard.addView(attMeta);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.1f);
        leftLp.rightMargin = UiKit.dp(this, 10);
        bento.addView(attCard, leftLp);

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout t1 = UiKit.card(this, 14, 14);
        t1.setOnClickListener(v -> selectTab(1, true));
        t1.addView(UiKit.text(this, "BUGUN", 10, UiKit.muted(this), true));
        t1.addView(UiKit.text(this, todayItems.size() + " dars", 22, UiKit.ink(this), true));
        rightCol.addView(t1, UiKit.vParams(UiKit.dp(this, 10)));

        LinearLayout t2 = UiKit.card(this, 14, 14);
        t2.setOnClickListener(v -> selectTab(2, true));
        t2.addView(UiKit.text(this, "MODULLAR", 10, UiKit.muted(this), true));
        t2.addView(UiKit.text(this, courseItems.size() + " fan", 22, UiKit.brand(this), true));
        rightCol.addView(t2);

        bento.addView(rightCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(bento, UiKit.vParams(UiKit.dp(this, 14)));

        // Quick Actions (Revolut-style circular buttons)
        LinearLayout qa = new LinearLayout(this);
        qa.setOrientation(LinearLayout.HORIZONTAL);
        qa.addView(quickBtn(R.drawable.ic_calendar, "Jadval", () -> selectTab(1, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        qa.addView(quickBtn(R.drawable.ic_book, "Fanlar", () -> selectTab(2, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        qa.addView(quickBtn(R.drawable.ic_award, "Baholar", () -> selectTab(3, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        qa.addView(quickBtn(R.drawable.ic_user, "Profil", () -> selectTab(5, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(qa, UiKit.vParams(UiKit.dp(this, 16)));

        // Spotlight Next Class Card
        if (!todayItems.isEmpty()) {
            Element first = todayItems.get(0);
            String tm = first.select("p.font-mono").text().trim();
            String sb = first.select("p.line-clamp-2").text().trim();
            LinearLayout spot = new LinearLayout(this);
            spot.setOrientation(LinearLayout.VERTICAL);
            spot.setBackground(UiKit.ripple(this, UiKit.spotlightBg(this, 24)));
            spot.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 18), UiKit.dp(this, 20), UiKit.dp(this, 18));
            spot.setOnClickListener(v -> selectTab(1, true));
            spot.addView(UiKit.text(this, "KEYINGI DARS  ·  " + tm, 10.5f, Color.parseColor("#FECDD3"), true));
            TextView sbTv = UiKit.text(this, sb, 19, Color.WHITE, true);
            sbTv.setPadding(0, UiKit.dp(this, 6), 0, 0);
            spot.addView(sbTv);
            if (todayItems.size() > 1) {
                Element next = todayItems.get(1);
                String nLine = "Keyin: " + next.select("p.font-mono").text().trim() + " — " + next.select("p.line-clamp-2").text().trim();
                TextView nt = UiKit.text(this, nLine, 12, Color.parseColor("#FFE4E6"), false);
                nt.setPadding(0, UiKit.dp(this, 8), 0, 0);
                nt.setMaxLines(1);
                spot.addView(nt);
            }
            content.addView(spot, UiKit.vParams(UiKit.dp(this, 16)));
        }

        // Horizontal Courses Carousel
        if (!courseItems.isEmpty()) {
            LinearLayout ch = new LinearLayout(this);
            ch.setOrientation(LinearLayout.HORIZONTAL);
            ch.setGravity(Gravity.CENTER_VERTICAL);
            ch.setPadding(UiKit.dp(this, 2), 0, UiKit.dp(this, 2), UiKit.dp(this, 10));
            ch.addView(UiKit.text(this, "Faol fanlar", 16, UiKit.ink(this), true),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView all = UiKit.text(this, "Hammasi ›", 12, UiKit.brand(this), true);
            all.setOnClickListener(v -> selectTab(2, true));
            ch.addView(all);
            content.addView(ch);

            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            LinearLayout strip = new LinearLayout(this);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < courseItems.size(); i++) {
                Element it = courseItems.get(i);
                String nm = it.select("p.line-clamp-3").text().trim();
                String ps = it.select("div.mb-1\\.5 span.font-semibold").text().trim();
                int pct = UiKit.parsePercent(ps);
                int col = pct >= 80 ? UiKit.okFg(this) : UiKit.brand(this);

                LinearLayout cc = UiKit.card(this, 14, 14);
                cc.setOnClickListener(v -> selectTab(2, true));
                cc.addView(UiKit.text(this, ps.isEmpty() ? "—" : ps, 24, col, true));
                TextView name = UiKit.text(this, nm, 12.5f, UiKit.ink(this), true);
                name.setMaxLines(2);
                name.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 10));
                cc.addView(name);
                cc.addView(UiKit.progressBar(this, pct, col), new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, 5)));

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UiKit.dp(this, 152), LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = UiKit.dp(this, 10);
                strip.addView(cc, lp);
            }
            hsv.addView(strip);
            content.addView(hsv, UiKit.vParams(UiKit.dp(this, 16)));
        }

        // Contract Strip
        if (!contractMain.isEmpty()) {
            LinearLayout k = UiKit.card(this, 16, 14);
            k.setOnClickListener(v -> selectTab(5, true));
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout l = new LinearLayout(this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.addView(UiKit.text(this, "KONTRAKT HOLATI", 10, UiKit.muted(this), true));
            l.addView(UiKit.text(this, contractMain, 19, UiKit.ink(this), true));
            r.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(UiKit.icon(this, R.drawable.ic_chevron, 18, UiKit.muted(this)));
            k.addView(r);
            content.addView(k, UiKit.vParams(UiKit.dp(this, 12)));
        }
    }

    private LinearLayout quickBtn(int iconRes, String label, Runnable onClick) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(v -> onClick.run());
        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(UiKit.ripple(this, UiKit.round(this, UiKit.surface(this), UiKit.line(this), 1, 99)));
        ImageView iv = UiKit.icon(this, iconRes, 21, UiKit.brand(this));
        circle.addView(iv, new FrameLayout.LayoutParams(UiKit.dp(this, 21), UiKit.dp(this, 21), Gravity.CENTER));
        b.addView(circle, new LinearLayout.LayoutParams(UiKit.dp(this, 52), UiKit.dp(this, 52)));
        TextView lb = UiKit.text(this, label, 11.5f, UiKit.muted(this), true);
        lb.setPadding(0, UiKit.dp(this, 6), 0, 0);
        b.addView(lb);
        return b;
    }

    private int[] parseAttPair(Element sec) {
        int a = 0, m = 0;
        Elements dts = sec.select("dl dt");
        Elements dds = sec.select("dl dd");
        for (int i = 0; i < Math.min(dts.size(), dds.size()); i++) {
            String k = dts.get(i).text().toLowerCase();
            String v = dds.get(i).text().replaceAll("[^0-9]", "");
            if (v.isEmpty()) continue;
            try {
                if (k.contains("qatnash")) a = Integer.parseInt(v);
                else if (k.contains("qoldir")) m = Integer.parseInt(v);
            } catch (Exception ignored) {}
        }
        return new int[]{a, m};
    }

    private void fetchTab(int idx) {
        String url = urlOf(idx);
        io.execute(() -> {
            try {
                String cookie = CookieManager.getInstance().getCookie("https://lms.tmci.uz");
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(12000);
                c.setReadTimeout(12000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 Android TMCI-LMS-App/5.0");
                if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
                int code = c.getResponseCode();
                if (c.getURL().toString().contains("/auth/login") || code == 401 || code == 403) {
                    ui.post(() -> openPortal("https://lms.tmci.uz/auth/login", true));
                    return;
                }
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
                br.close();
                String html = sb.toString();
                if (html.contains("g-recaptcha-response") && html.contains("name=\"password\"")) {
                    ui.post(() -> openPortal("https://lms.tmci.uz/auth/login", true));
                    return;
                }
                prefs.edit().putString("tab_" + idx, html).apply();
                ui.post(() -> { if (activeTab == idx) renderTab(idx, html); });
            } catch (Exception ignored) {}
        });
    }

    private void openPortal(String url, boolean ret) {
        Intent i = new Intent(this, PortalActivity.class);
        i.putExtra(PORTAL_URL_KEY, url);
        i.putExtra(PORTAL_RET_KEY, ret);
        startActivity(i);
    }

    private String urlOf(int idx) {
        if (idx == 1) return URL_SCHED;
        if (idx == 2) return URL_COURSES;
        if (idx == 3) return URL_GRADES;
        if (idx == 5) return URL_INFO;
        if (idx == 6) return URL_PLAN;
        if (idx == 7) return URL_BOOKS;
        if (idx == 8) return URL_ANN;
        if (idx == 9) return URL_ONLINE;
        if (idx == 10) return URL_ACAL;
        if (idx == 11) return URL_EVAL;
        if (idx == 12) return URL_FAQ;
        return URL_DASH;
    }

    private String titleOf(int idx) {
        if (idx == 1) return "Jadval";
        if (idx == 2) return "Fanlar";
        if (idx == 3) return "Baholar";
        if (idx == 5) return "Profil";
        if (idx == 6) return "Shaxsiy reja";
        if (idx == 7) return "Kutubxona";
        if (idx == 8) return "E'lonlar";
        if (idx == 9) return "Onlayn jadval";
        if (idx == 10) return "Kalendar";
        if (idx == 11) return "So'rovnomalar";
        if (idx == 12) return "FAQ";
        return "Asosiy";
    }
}