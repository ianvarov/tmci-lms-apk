package uz.tmci.lms;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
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
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final String PREFS = "tmci_native_cache_v7";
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
    private static final String URL_PAYMENTS_JSON = "https://lms.tmci.uz/student/info/payment-history/data";
    private static final String URL_CERT_JSON = "https://lms.tmci.uz/student/certificate/data";

    private static final String PORTAL_URL_KEY = "extra_url";
    private static final String PORTAL_RET_KEY = "extra_return_dashboard";
    private static final int LOGIN_REQ = 2001;

    private SharedPreferences prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final AtomicBoolean loginInFlight = new AtomicBoolean(false);

    private ScrollView scrollView;
    private LinearLayout content;
    private LinearLayout dock;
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
        w.getDecorView().setSystemUiVisibility(0);

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(UiKit.bg(this));

        scrollView = new ScrollView(this);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setClipToPadding(false);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 12), UiKit.dp(this, 16), UiKit.dp(this, 128));
        scrollView.addView(content);
        frame.addView(scrollView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        dock = buildDock();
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
        if (!loginInFlight.get() && activeTab < 4) fetchTab(activeTab);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == LOGIN_REQ) {
            loginInFlight.set(false);
            if (resultCode == RESULT_OK) {
                fetchTab(activeTab);
            }
        }
        super.onActivityResult(requestCode, resultCode, data);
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
        LinearLayout d = new LinearLayout(this);
        d.setOrientation(LinearLayout.HORIZONTAL);
        d.setGravity(Gravity.CENTER_VERTICAL);
        d.setBackground(UiKit.round(this, UiKit.dockBg(this), UiKit.line(this), 1, 99));
        d.setElevation(UiKit.dp(this, 12));
        d.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 6), UiKit.dp(this, 10), UiKit.dp(this, 6));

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
            d.addView(tab, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        }
        return d;
    }

    private void updateDock(int idx) {
        int highlight = (idx >= 5) ? 4 : idx;
        for (int i = 0; i < 5; i++) {
            boolean active = (i == highlight);
            tabIcons[i].setColorFilter(active ? UiKit.brand(this) : UiKit.muted(this));
            tabDots[i].setVisibility(active ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private FrameLayout buildGridMenu() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#C8000000"));
        overlay.setElevation(UiKit.dp(this, 60));
        overlay.setOnClickListener(v -> hideMenu());

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(UiKit.round(this, UiKit.surface(this), UiKit.line(this), 1, 28));
        sheet.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 12), UiKit.dp(this, 16), UiKit.dp(this, 22));
        sheet.setClickable(true);

        View handle = new View(this);
        handle.setBackground(UiKit.round(this, UiKit.line(this), 0, 0, 99));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(UiKit.dp(this, 42), UiKit.dp(this, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = UiKit.dp(this, 14);
        sheet.addView(handle, hlp);

        TextView head = UiKit.text(this, Lang.t(this, "Tezkor bo'limlar", "Quick sections"), 18, UiKit.ink(this), true);
        head.setPadding(UiKit.dp(this, 4), 0, 0, UiKit.dp(this, 12));
        sheet.addView(head);

        String[][] tiles = {
            {"user", "Profil / ID", "TAB:5"},
            {"clock", "Onlayn jadval", "TAB:9"},
            {"file", "To'lovlar", "TAB:13"},
            {"award", "Sertifikat", "TAB:14"},
            {"book", "Kutubxona", "TAB:7"},
            {"calendar", "Kalendar", "TAB:10"},
            {"bell", "E'lonlar", "TAB:8"},
            {"check", "So'rovnoma", "TAB:11"},
            {"file", "Shaxsiy reja", "TAB:6"},
            {"settings", "Parol", "https://lms.tmci.uz/profile/password"},
            {"settings", Lang.isEn(this) ? "Til: UZ" : "Lang: EN", "LANG_TOGGLE"},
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
        slp.bottomMargin = UiKit.dp(this, 18);
        overlay.addView(sheet, slp);
        return overlay;
    }

    private LinearLayout menuTile(String[] it) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.HORIZONTAL);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 12), UiKit.dp(this, 12), UiKit.dp(this, 12));
        t.setBackground(UiKit.ripple(this, UiKit.round(this, UiKit.surface2(this), UiKit.line(this), 1, 16)));
        t.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            hideMenu();
            if (it[2].startsWith("TAB:")) selectTab(Integer.parseInt(it[2].substring(4)), true);
            else if ("LANG_TOGGLE".equals(it[2])) { Lang.toggle(this); recreate(); }
            else if ("LOGIN".equals(it[2])) openLoginOnce();
            else openPortal(it[2], false);
        });
        int iconRes = getResources().getIdentifier("ic_" + it[0], "drawable", getPackageName());
        FrameLayout box = new FrameLayout(this);
        box.setBackground(UiKit.round(this, UiKit.brandSoft(this), 0, 0, 10));
        box.addView(UiKit.icon(this, iconRes != 0 ? iconRes : R.drawable.ic_grid, 17, UiKit.brand(this)),
                new FrameLayout.LayoutParams(UiKit.dp(this, 17), UiKit.dp(this, 17), Gravity.CENTER));
        t.addView(box, new LinearLayout.LayoutParams(UiKit.dp(this, 34), UiKit.dp(this, 34)));
        TextView lb = UiKit.text(this, it[1], 12.5f, UiKit.ink(this), true);
        lb.setPadding(UiKit.dp(this, 10), 0, 0, 0);
        lb.setMaxLines(1);
        lb.setEllipsize(TextUtils.TruncateAt.END);
        t.addView(lb, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private LinearLayout.LayoutParams tileLp(int rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = UiKit.dp(this, rightDp);
        return lp;
    }

    private void showMenu() {
        dock.setVisibility(View.GONE);
        menuOverlay.setAlpha(0f);
        menuOverlay.bringToFront();
        menuOverlay.setVisibility(View.VISIBLE);
        menuOverlay.animate().alpha(1f).setDuration(180).start();
    }

    private void hideMenu() {
        menuOverlay.animate().alpha(0f).setDuration(130)
                .withEndAction(() -> {
                    menuOverlay.setVisibility(View.GONE);
                    dock.setVisibility(View.VISIBLE);
                }).start();
    }

    private void selectTab(int idx, boolean scrollTop) {
        activeTab = idx;
        updateDock(idx);
        if (scrollTop) scrollView.scrollTo(0, 0);

        String cached = prefs.getString("tab_" + idx, null);
        if (cached != null && !cached.isEmpty()) {
            renderTab(idx, cached);
        } else {
            renderSkeleton(titleOf(idx));
        }
        content.setAlpha(0.75f);
        content.animate().alpha(1f).setDuration(180).start();
        fetchTab(idx);
    }

    private void renderSkeleton(String title) {
        content.removeAllViews();
        content.addView(UiKit.header(this, title, "Yuklanmoqda...", () -> fetchTab(activeTab)));
        for (int i = 0; i < 4; i++) {
            View sk = new View(this);
            sk.setBackground(UiKit.round(this, UiKit.surface(this), UiKit.line(this), 1, 18));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, i == 0 ? 112 : 76));
            lp.bottomMargin = UiKit.dp(this, 12);
            content.addView(sk, lp);
        }
    }

    private void renderTab(int idx, String payload) {
        if (idx == 0) renderDashboard(payload);
        else if (idx == 1) ScheduleRenderer.render(this, content, payload, () -> fetchTab(1), u -> openPortal(u, false));
        else if (idx == 2) CoursesRenderer.render(this, content, payload, () -> fetchTab(2), u -> openPortal(u, false));
        else if (idx == 3) GradesRenderer.render(this, content, payload, () -> fetchTab(3), u -> openPortal(u, false));
        else if (idx == 5) InfoRenderer.render(this, content, payload, () -> fetchTab(5), u -> openPortal(u, false));
        else if (idx == 6) StudyPlanRenderer.render(this, content, payload, () -> fetchTab(6), u -> openPortal(u, false));
        else if (idx == 7) BooksRenderer.render(this, content, payload, () -> fetchTab(7), u -> openPortal(u, false));
        else if (idx == 8) SecondaryRenderer.render(this, content, "E'lonlar", "Institut yangiliklari", URL_ANN, payload, () -> fetchTab(8), u -> openPortal(u, false));
        else if (idx == 9) SecondaryRenderer.render(this, content, "Onlayn jadval", "Masofaviy darslar", URL_ONLINE, payload, () -> fetchTab(9), u -> openPortal(u, false));
        else if (idx == 10) SecondaryRenderer.render(this, content, "Kalendar", "Akademik kalendar", URL_ACAL, payload, () -> fetchTab(10), u -> openPortal(u, false));
        else if (idx == 11) SecondaryRenderer.render(this, content, "So'rovnomalar", "Talaba baholashlari", URL_EVAL, payload, () -> fetchTab(11), u -> openPortal(u, false));
        else if (idx == 12) SecondaryRenderer.render(this, content, "FAQ", "Savol-javoblar", URL_FAQ, payload, () -> fetchTab(12), u -> openPortal(u, false));
        else if (idx == 13) renderPayments(payload);
        else if (idx == 14) renderCertificates(payload);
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

        content.addView(UiKit.header(this, greeting, "TMCI OBSIDIAN PORTAL", () -> fetchTab(0)));

        // Bento Grid (no clipped bottom label!)
        LinearLayout bento = new LinearLayout(this);
        bento.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout attCard = UiKit.card(this, 12, 14);
        attCard.setGravity(Gravity.CENTER);
        attCard.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 14), UiKit.dp(this, 12), UiKit.dp(this, 16));
        AttendanceRingView ring = new AttendanceRingView(this);
        ring.setPercent(attPct);
        attCard.addView(ring, new LinearLayout.LayoutParams(UiKit.dp(this, 98), UiKit.dp(this, 98)));
        TextView attMeta = UiKit.text(this, attended + " bor \u00B7 " + missed + " yo'q", 11, UiKit.muted(this), true);
        attMeta.setGravity(Gravity.CENTER);
        attMeta.setPadding(0, UiKit.dp(this, 8), 0, 0);
        attCard.addView(attMeta);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.1f);
        leftLp.rightMargin = UiKit.dp(this, 10);
        bento.addView(attCard, leftLp);

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout t1 = UiKit.card(this, 14, 14);
        t1.setOnClickListener(v -> selectTab(1, true));
        t1.addView(UiKit.text(this, Lang.t(this, "BUGUN", "TODAY"), 10, UiKit.muted(this), true));
        t1.addView(UiKit.text(this, todayItems.size() + Lang.t(this, " dars", " classes"), 22, UiKit.ink(this), true));
        rightCol.addView(t1, UiKit.vParams(UiKit.dp(this, 10)));

        LinearLayout t2 = UiKit.card(this, 14, 14);
        t2.setOnClickListener(v -> selectTab(2, true));
        t2.addView(UiKit.text(this, Lang.t(this, "MODULLAR", "MODULES"), 10, UiKit.muted(this), true));
        t2.addView(UiKit.text(this, courseItems.size() + Lang.t(this, " fan", " courses"), 22, UiKit.brand(this), true));
        rightCol.addView(t2);

        bento.addView(rightCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(bento, UiKit.vParams(UiKit.dp(this, 16)));

        // Centered Quick Action Circles
        LinearLayout qa = new LinearLayout(this);
        qa.setOrientation(LinearLayout.HORIZONTAL);
        qa.addView(quickBtn(R.drawable.ic_calendar, Lang.t(this, "Jadval", "Schedule"), () -> selectTab(1, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        qa.addView(quickBtn(R.drawable.ic_book, Lang.t(this, "Fanlar", "Courses"), () -> selectTab(2, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        qa.addView(quickBtn(R.drawable.ic_award, Lang.t(this, "Baholar", "Grades"), () -> selectTab(3, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        qa.addView(quickBtn(R.drawable.ic_user, Lang.t(this, "Profil", "Profile"), () -> selectTab(5, true)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        content.addView(qa, UiKit.vParams(UiKit.dp(this, 18)));

        // Next Class Spotlight
        if (!todayItems.isEmpty()) {
            Element first = todayItems.get(0);
            String tm = first.select("p.font-mono").text().trim();
            String sb = first.select("p.line-clamp-2").text().trim();
            LinearLayout spot = new LinearLayout(this);
            spot.setOrientation(LinearLayout.VERTICAL);
            spot.setBackground(UiKit.ripple(this, UiKit.spotlightBg(this, 24)));
            spot.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 18), UiKit.dp(this, 20), UiKit.dp(this, 18));
            spot.setOnClickListener(v -> selectTab(1, true));
            spot.addView(UiKit.text(this, Lang.t(this, "KEYINGI DARS  \u00B7  ", "NEXT CLASS  \u00B7  ") + tm, 10.5f, Color.parseColor("#FECDD3"), true));
            TextView sbTv = UiKit.text(this, sb, 19, Color.WHITE, true);
            sbTv.setPadding(0, UiKit.dp(this, 6), 0, 0);
            spot.addView(sbTv);
            if (todayItems.size() > 1) {
                Element next = todayItems.get(1);
                String nLine = "Keyin: " + next.select("p.font-mono").text().trim() + " \u2014 " + next.select("p.line-clamp-2").text().trim();
                TextView nt = UiKit.text(this, nLine, 12, Color.parseColor("#FFE4E6"), false);
                nt.setPadding(0, UiKit.dp(this, 8), 0, 0);
                nt.setMaxLines(1);
                nt.setEllipsize(TextUtils.TruncateAt.END);
                spot.addView(nt);
            }
            content.addView(spot, UiKit.vParams(UiKit.dp(this, 18)));
        }

        // Equal-height Horizontal Courses Carousel
        if (!courseItems.isEmpty()) {
            LinearLayout ch = new LinearLayout(this);
            ch.setOrientation(LinearLayout.HORIZONTAL);
            ch.setGravity(Gravity.CENTER_VERTICAL);
            ch.setPadding(UiKit.dp(this, 2), 0, UiKit.dp(this, 2), UiKit.dp(this, 10));
            ch.addView(UiKit.text(this, Lang.t(this, "Faol fanlar", "Active courses"), 16, UiKit.ink(this), true),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView all = UiKit.text(this, Lang.t(this, "Hammasi \u203A", "See all \u203A"), 12, UiKit.brand(this), true);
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
                cc.addView(UiKit.text(this, ps.isEmpty() ? "\u2014" : ps, 24, col, true));
                TextView name = UiKit.text(this, nm, 12.5f, UiKit.ink(this), true);
                name.setLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 10));
                cc.addView(name);
                cc.addView(UiKit.progressBar(this, pct, col), new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, UiKit.dp(this, 5)));

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(UiKit.dp(this, 156), LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = UiKit.dp(this, 10);
                strip.addView(cc, lp);
            }
            hsv.addView(strip);
            content.addView(hsv, UiKit.vParams(UiKit.dp(this, 16)));
        }

        // Contract Strip (tap -> Native Payment History)
        if (!contractMain.isEmpty()) {
            LinearLayout k = UiKit.card(this, 16, 14);
            k.setOnClickListener(v -> selectTab(13, true));
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout l = new LinearLayout(this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.addView(UiKit.text(this, Lang.t(this, "KONTRAKT HOLATI", "CONTRACT STATUS"), 10, UiKit.muted(this), true));
            l.addView(UiKit.text(this, contractMain, 19, UiKit.ink(this), true));
            r.addView(l, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(UiKit.icon(this, R.drawable.ic_chevron, 18, UiKit.muted(this)));
            k.addView(r);
            content.addView(k, UiKit.vParams(UiKit.dp(this, 12)));
        }

        // Quick Native Service Shortcuts
        LinearLayout svcRow = new LinearLayout(this);
        svcRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout payCard = UiKit.card(this, 14, 14);
        payCard.setOnClickListener(v -> selectTab(13, true));
        payCard.addView(UiKit.text(this, Lang.t(this, "TO'LOVLAR", "PAYMENTS"), 10, UiKit.muted(this), true));
        payCard.addView(UiKit.text(this, "Tarix & Cheklar", 13.5f, UiKit.ink(this), true));
        svcRow.addView(payCard, tileLp(8));

        LinearLayout certCard = UiKit.card(this, 14, 14);
        certCard.setOnClickListener(v -> selectTab(14, true));
        certCard.addView(UiKit.text(this, Lang.t(this, "SERTIFIKAT", "CERTIFICATES"), 10, UiKit.muted(this), true));
        certCard.addView(UiKit.text(this, "Transkript PDF", 13.5f, UiKit.ink(this), true));
        svcRow.addView(certCard, tileLp(0));
        content.addView(svcRow, UiKit.vParams(UiKit.dp(this, 8)));
    }

    private void renderPayments(String jsonStr) {
        content.removeAllViews();
        content.addView(UiKit.header(this, "To'lovlar tarixi", "Kontrakt va to'lov cheklari", () -> fetchTab(13)));
        try {
            JSONObject root = new JSONObject(jsonStr);
            JSONArray data = root.optJSONArray("data");
            if (data == null || data.length() == 0) {
                LinearLayout empty = UiKit.card(this, 16, 18);
                empty.addView(UiKit.text(this, "To'lovlar topilmadi.", 14, UiKit.muted(this), false));
                content.addView(empty, UiKit.vParams(UiKit.dp(this, 12)));
                return;
            }
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                LinearLayout card = UiKit.card(this, 16, 14);
                String sum = o.optString("sum", "-");
                String pDate = o.optString("payment_date", "");
                String cNum = o.optString("contract_number", "");
                String cDate = o.optString("contract_date", "");
                card.addView(UiKit.text(this, sum, 18, UiKit.okFg(this), true));
                card.addView(UiKit.text(this, "Sana: " + pDate, 12.5f, UiKit.ink(this), false));
                if (!cNum.isEmpty()) {
                    card.addView(UiKit.text(this, "Shartnoma: " + cNum + (cDate.isEmpty() ? "" : " (" + cDate + ")"),
                            11.5f, UiKit.muted(this), false));
                }
                content.addView(card, UiKit.vParams(UiKit.dp(this, 10)));
            }
        } catch (Exception e) {
            LinearLayout err = UiKit.card(this, 16, 16);
            err.addView(UiKit.text(this, "Ma'lumotni o'qib bo'lmadi.", 13, UiKit.muted(this), false));
            content.addView(err, UiKit.vParams(UiKit.dp(this, 12)));
        }
    }

    private void renderCertificates(String jsonStr) {
        content.removeAllViews();
        content.addView(UiKit.header(this, "Sertifikatlar", "Ma'lumotnoma va transkriptlar", () -> fetchTab(14)));
        try {
            JSONObject root = new JSONObject(jsonStr);
            JSONArray data = root.optJSONArray("data");
            if (data == null || data.length() == 0) {
                LinearLayout empty = UiKit.card(this, 16, 18);
                empty.addView(UiKit.text(this, "Hozircha so'rovlar yo'q.", 14, UiKit.muted(this), false));
                empty.setOnClickListener(v -> openPortal("https://lms.tmci.uz/student/certificate", false));
                content.addView(empty, UiKit.vParams(UiKit.dp(this, 12)));
                return;
            }
            for (int i = 0; i < data.length(); i++) {
                JSONObject o = data.optJSONObject(i);
                if (o == null) continue;
                LinearLayout card = UiKit.card(this, 16, 14);
                String type = Jsoup.parse(o.optString("type_format", "Hujjat")).text();
                String status = Jsoup.parse(o.optString("status_format", "")).text();
                String dlHtml = o.optString("download_transcript", "");
                String dlUrl = Jsoup.parse(dlHtml).select("a[href]").attr("href");

                card.addView(UiKit.text(this, type, 15, UiKit.ink(this), true));
                if (!status.isEmpty()) {
                    card.addView(UiKit.text(this, status, 12, UiKit.brand(this), true));
                }
                if (dlUrl != null && !dlUrl.isEmpty()) {
                    TextView btn = UiKit.text(this, "Yuklab olish (PDF)", 12.5f, Color.WHITE, true);
                    btn.setGravity(Gravity.CENTER);
                    btn.setBackground(UiKit.round(this, UiKit.brand(this), 0, 0, 12));
                    btn.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 10), UiKit.dp(this, 12), UiKit.dp(this, 10));
                    btn.setOnClickListener(v -> {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(dlUrl))); }
                        catch (Exception ex) { openPortal(dlUrl, false); }
                    });
                    card.addView(btn, UiKit.vParams(UiKit.dp(this, 10)));
                }
                content.addView(card, UiKit.vParams(UiKit.dp(this, 10)));
            }
        } catch (Exception e) {
            LinearLayout err = UiKit.card(this, 16, 16);
            err.addView(UiKit.text(this, "Ma'lumotni o'qib bo'lmadi.", 13, UiKit.muted(this), false));
            content.addView(err, UiKit.vParams(UiKit.dp(this, 12)));
        }
    }

    private LinearLayout quickBtn(int iconRes, String label, Runnable onClick) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            onClick.run();
        });
        FrameLayout circle = new FrameLayout(this);
        circle.setBackground(UiKit.ripple(this, UiKit.round(this, UiKit.surface(this), UiKit.line(this), 1, 99)));
        ImageView iv = UiKit.icon(this, iconRes, 21, UiKit.brand(this));
        circle.addView(iv, new FrameLayout.LayoutParams(UiKit.dp(this, 21), UiKit.dp(this, 21), Gravity.CENTER));
        b.addView(circle, new LinearLayout.LayoutParams(UiKit.dp(this, 54), UiKit.dp(this, 54)));

        TextView lb = new TextView(this);
        lb.setText(label);
        lb.setTextColor(UiKit.muted(this));
        lb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        lb.setTypeface(null, Typeface.BOLD);
        lb.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 7);
        b.addView(lb, lp);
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
        boolean isJson = (idx == 13 || idx == 14);
        io.execute(() -> {
            try {
                String cookie = CookieManager.getInstance().getCookie("https://lms.tmci.uz");
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(true);
                c.setConnectTimeout(12000);
                c.setReadTimeout(15000);
                c.setRequestProperty("User-Agent", "Mozilla/5.0 Android TMCI-LMS-App/7.0");
                if (isJson) {
                    c.setRequestProperty("Accept", "application/json");
                    c.setRequestProperty("X-Requested-With", "XMLHttpRequest");
                }
                if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
                int code = c.getResponseCode();
                if (c.getURL().toString().contains("/auth/login") || code == 401 || code == 403) {
                    ui.post(this::openLoginOnce);
                    return;
                }
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
                br.close();
                String body = sb.toString();
                if (!isJson && body.contains("g-recaptcha-response") && body.contains("name=\"password\"")) {
                    ui.post(this::openLoginOnce);
                    return;
                }
                prefs.edit().putString("tab_" + idx, body).apply();
                ui.post(() -> { if (activeTab == idx) renderTab(idx, body); });
            } catch (Exception ignored) {}
        });
    }

    private void openLoginOnce() {
        if (!loginInFlight.compareAndSet(false, true)) return;
        Intent i = new Intent(this, PortalActivity.class);
        i.putExtra(PORTAL_URL_KEY, "https://lms.tmci.uz/auth/login");
        i.putExtra(PORTAL_RET_KEY, true);
        startActivityForResult(i, LOGIN_REQ);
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
        if (idx == 13) return URL_PAYMENTS_JSON;
        if (idx == 14) return URL_CERT_JSON;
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
        if (idx == 13) return "To'lovlar tarixi";
        if (idx == 14) return "Sertifikatlar";
        return "Asosiy";
    }
}