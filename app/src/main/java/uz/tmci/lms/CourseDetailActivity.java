package uz.tmci.lms;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.CookieManager;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CourseDetailActivity extends Activity {

    private static final int BG_DARK = Color.parseColor("#09090D");
    private static final int BG_CARD = Color.parseColor("#13131C");
    private static final int BG_SOFT = Color.parseColor("#1C1C28");
    private static final int BORDER = Color.parseColor("#252536");
    private static final int ACCENT = Color.parseColor("#F43F5E");
    private static final int EMERALD = Color.parseColor("#10B981");
    private static final int BLUE = Color.parseColor("#3B82F6");
    private static final int AMBER = Color.parseColor("#F59E0B");
    private static final int TEXT = Color.parseColor("#F8FAFC");
    private static final int TEXT_DIM = Color.parseColor("#94A3B8");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private String courseUrl = "";
    private String subjectId = "";
    private String semesterId = "24";
    private String lang = "uz";
    private String csrfToken = "";
    private String courseTitle = "Fan tafsilotlari";
    private String activeTab = "lecture";

    private JSONObject cachedData;
    private LinearLayout contentContainer;
    private LinearLayout tabBar;
    private TextView titleView;
    private ProgressBar loader;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(BG_DARK);
        getWindow().setNavigationBarColor(BG_DARK);

        courseUrl = getIntent().getStringExtra("url");
        if (courseUrl == null || courseUrl.isEmpty()) {
            finish();
            return;
        }
        parseUrlMeta(courseUrl);
        buildShell();
        loadCourse();
    }

        private boolean skipFirstResume = true;
    @Override protected void onResume() { super.onResume(); if (skipFirstResume) { skipFirstResume = false; return; } loadCourse(); }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void parseUrlMeta(String url) {
        Matcher m = Pattern.compile("/student/my-course/calendar/(\\d+)-(\\d+)(?:-([a-z]{2}))?").matcher(url);
        if (m.find()) {
            subjectId = m.group(1);
            semesterId = m.group(2);
            if (m.group(3) != null) lang = m.group(3);
        }
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(16), dp(14), dp(16), dp(12));

        ImageView backBtn = new ImageView(this);
        backBtn.setImageResource(R.drawable.ic_chevron);
        backBtn.setRotation(180f);
        backBtn.setColorFilter(TEXT);
        backBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        backBtn.setBackground(roundRect(BG_CARD, dp(12), BORDER, dp(1)));
        backBtn.setOnClickListener(v -> finish());
        topBar.addView(backBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        titleView = new TextView(this);
        titleView.setText(courseTitle);
        titleView.setTextColor(TEXT);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMargins(dp(12), 0, dp(12), 0);
        topBar.addView(titleView, tLp);

        ImageView refreshBtn = new ImageView(this);
        refreshBtn.setImageResource(R.drawable.ic_refresh);
        refreshBtn.setColorFilter(TEXT_DIM);
        refreshBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        refreshBtn.setBackground(roundRect(BG_CARD, dp(12), BORDER, dp(1)));
        refreshBtn.setOnClickListener(v -> loadCourse());
        topBar.addView(refreshBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        root.addView(topBar);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(dp(16), dp(0), dp(16), dp(12));

        LinearLayout checkIn = makeActionPill("Check-in", R.drawable.ic_user, ACCENT, TEXT, v -> { Intent ci = new Intent(this, PortalActivity.class); ci.putExtra("url", courseUrl); ci.putExtra("force_web", true); ci.putExtra("auto_checkin", true); startActivity(ci); });
        actions.addView(checkIn, weightLp(0, dp(6)));

        String attUrl = "https://lms.tmci.uz/student/my-course/attendance/" + subjectId + "-" + semesterId;
        LinearLayout attendance = makeActionPill(Lang.t(this, "Davomat", "Attendance"), R.drawable.ic_check, BG_CARD, TEXT, v -> openWeb(attUrl, true));
        actions.addView(attendance, weightLp(dp(6), 0));

        root.addView(actions);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(dp(16), dp(0), dp(16), dp(10));
        hsv.addView(tabBar);
        root.addView(hsv);

        loader = new ProgressBar(this);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        lLp.gravity = Gravity.CENTER_HORIZONTAL;
        lLp.topMargin = dp(40);
        root.addView(loader, lLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setPadding(dp(16), dp(4), dp(16), dp(40));
        scroll.addView(contentContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void loadCourse() {
        loader.setVisibility(View.VISIBLE);
        contentContainer.removeAllViews();

        executor.execute(() -> {
            try {
                String html = httpGet(courseUrl, false);
                Document doc = Jsoup.parse(html);

                Element meta = doc.selectFirst("meta[name=csrf-token]");
                if (meta != null) csrfToken = meta.attr("content");

                Element h1 = doc.selectFirst("main#sp-main h1, h1");
                if (h1 != null && !h1.text().trim().isEmpty()) {
                    courseTitle = h1.text().trim();
                }

                List<GeneralItem> generalItems = parseGeneralMaterials(doc);

                JSONObject json = null;
                if (!subjectId.isEmpty()) {
                    String dataUrl = "https://lms.tmci.uz/student/my-course/calendar/data/" + subjectId + "-" + semesterId + "-" + lang;
                    String raw = httpGet(dataUrl, true);
                    JSONObject parsed = new JSONObject(raw);
                    if (parsed.optBoolean("success", false)) {
                        json = parsed;
                    }
                }

                final JSONObject finalJson = json;
                main.post(() -> {
                    loader.setVisibility(View.GONE);
                    titleView.setText(courseTitle);
                    cachedData = finalJson;
                    renderAll(generalItems);
                });
            } catch (Exception e) {
                main.post(() -> {
                    loader.setVisibility(View.GONE);
                    Toast.makeText(this, "Yuklab bo'lmadi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    LinearLayout err = new LinearLayout(this);
                    err.setOrientation(LinearLayout.VERTICAL);
                    err.setGravity(Gravity.CENTER);
                    err.setPadding(dp(20), dp(24), dp(20), dp(24));
                    err.setBackground(roundRect(BG_CARD, dp(18), BORDER, dp(1)));

                    TextView tv = new TextView(this);
                    tv.setText("Ma'lumotlarni yuklashda xatolik yuz berdi.");
                    tv.setTextColor(TEXT_DIM);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    tv.setGravity(Gravity.CENTER);
                    err.addView(tv);

                    LinearLayout btn = makeActionPill("Web ko'rinishda ochish", R.drawable.ic_book, ACCENT, TEXT, v -> openWeb(courseUrl, true));
                    err.addView(btn, topMarginLp(dp(14)));
                    contentContainer.addView(err);
                });
            }
        });
    }

    private void renderAll(List<GeneralItem> generalItems) {
        contentContainer.removeAllViews();
        tabBar.removeAllViews();

        if (cachedData == null) {
            TextView tv = new TextView(this);
            tv.setText("Fan bo'yicha ma'lumot topilmadi.");
            tv.setTextColor(TEXT_DIM);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            contentContainer.addView(tv);
            renderGeneralCard(generalItems);
            return;
        }

        JSONObject stats = cachedData.optJSONObject("progress_stats");
        if (stats != null) {
            int overall = (int) Math.round(stats.optDouble("overall_progress", 0));
            int cThemes = stats.optInt("completed_themes", 0);
            int tThemes = stats.optInt("total_themes", 0);
            int cVideos = stats.optInt("completed_videos", 0);
            int tVideos = stats.optInt("total_videos", 0);
            int cTests = stats.optInt("completed_tests", 0);
            int tTests = stats.optInt("total_tests", 0);

            LinearLayout hero = new LinearLayout(this);
            hero.setOrientation(LinearLayout.VERTICAL);
            hero.setPadding(dp(16), dp(16), dp(16), dp(16));
            hero.setBackground(roundRect(BG_CARD, dp(20), BORDER, dp(1)));

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView lbl = new TextView(this);
            lbl.setText(Lang.t(this, "UMUMIY JARAYON", "OVERALL PROGRESS"));
            lbl.setTextColor(TEXT_DIM);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            lbl.setTypeface(null, Typeface.BOLD);
            top.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView pct = new TextView(this);
            pct.setText(overall + "%");
            pct.setTextColor(overall >= 80 ? EMERALD : (overall >= 50 ? AMBER : ACCENT));
            pct.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            pct.setTypeface(null, Typeface.BOLD);
            top.addView(pct);

            hero.addView(top);
            View pb = makeProgressBar(overall, overall >= 80 ? EMERALD : ACCENT);
            LinearLayout.LayoutParams pbLp = topMarginLp(dp(10));
            pbLp.height = dp(7);
            hero.addView(pb, pbLp);

            LinearLayout kpis = new LinearLayout(this);
            kpis.setOrientation(LinearLayout.HORIZONTAL);
            kpis.addView(makeKpiTile(Lang.t(this, "Mavzular", "Topics"), cThemes + "/" + tThemes, BLUE), weightLp(0, dp(4)));
            kpis.addView(makeKpiTile(Lang.t(this, "Videolar", "Videos"), cVideos + "/" + tVideos, EMERALD), weightLp(dp(4), dp(4)));
            kpis.addView(makeKpiTile(Lang.t(this, "Testlar", "Tests"), cTests + "/" + tTests, AMBER), weightLp(dp(4), 0));
            hero.addView(kpis, topMarginLp(dp(14)));

            LinearLayout.LayoutParams hLp = topMarginLp(0);
            hLp.bottomMargin = dp(14);
            contentContainer.addView(hero, hLp);
        }

        JSONObject types = cachedData.optJSONObject("types");
        if (types != null) {
            String[] order = new String[]{"lecture", "practice", "lab", "tutorial"};
            List<String> available = new ArrayList<>();
            for (String k : order) {
                JSONArray arr = types.optJSONArray(k);
                if (arr != null && arr.length() > 0) available.add(k);
            }
            if (!available.isEmpty() && !available.contains(activeTab)) {
                activeTab = available.get(0);
            }

            if (available.size() > 1) {
                for (String key : available) {
                    boolean selected = key.equals(activeTab);
                    TextView tab = new TextView(this);
                    tab.setText(translateTab(key).toUpperCase());
                    tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    tab.setTypeface(null, Typeface.BOLD);
                    tab.setTextColor(selected ? TEXT : TEXT_DIM);
                    tab.setPadding(dp(16), dp(9), dp(16), dp(9));
                    tab.setBackground(roundRect(selected ? ACCENT : BG_CARD, dp(99), selected ? 0 : BORDER, selected ? 0 : dp(1)));
                    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    tLp.rightMargin = dp(8);
                    tab.setOnClickListener(v -> {
                        activeTab = key;
                        renderAll(generalItems);
                    });
                    tabBar.addView(tab, tLp);
                }
            }

            JSONArray topics = types.optJSONArray(activeTab);
            if (topics != null) {
                for (int i = 0; i < topics.length(); i++) {
                    JSONObject item = topics.optJSONObject(i);
                    if (item != null) addTopicCard(item, activeTab);
                }
            }
        }

        renderGeneralCard(generalItems);
    }

    private void addTopicCard(JSONObject item, String subjectType) {
        int num = item.optInt("number", 0);
        String theme = item.optString("theme", "Mavzu").trim();
        String date = item.optString("date_format", "");
        boolean canView = item.optBoolean("can_view", true);
        int itemId = item.optInt("id", 0);

        String displayTitle = theme;
        if (num > 0 && !theme.matches("^\\d+[-.\\s].*")) {
            displayTitle = num + ". " + theme;
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(BG_CARD, dp(18), BORDER, dp(1)));
        card.setPadding(dp(14), dp(14), dp(14), dp(12));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(displayTitle);
        title.setTextColor(canView ? TEXT : TEXT_DIM);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!date.isEmpty()) {
            TextView dt = new TextView(this);
            dt.setText(date);
            dt.setTextColor(TEXT_DIM);
            dt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            dt.setPadding(dp(8), 0, 0, 0);
            head.addView(dt);
        }
        card.addView(head);

        if (!canView) {
            TextView locked = new TextView(this);
            locked.setText("Hozircha yopiq");
            locked.setTextColor(TEXT_DIM);
            locked.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            locked.setPadding(0, dp(8), 0, dp(2));
            card.addView(locked);
            LinearLayout.LayoutParams cLp = topMarginLp(0);
            cLp.bottomMargin = dp(10);
            contentContainer.addView(card, cLp);
            return;
        }

        boolean hasRows = false;
        hasRows |= addResourceArray(card, item.optJSONArray("distanceVideos"), "Video dars", "video", BLUE, subjectType, true, itemId);
        hasRows |= addResourceArray(card, item.optJSONArray("videos"), "Video dars", "video", BLUE, subjectType, false, itemId);
        hasRows |= addResourceArray(card, item.optJSONArray("distanceFiles"), "O'quv materiali", "file", ACCENT, subjectType, true, itemId);
        hasRows |= addResourceArray(card, item.optJSONArray("subjectFiles"), "O'quv materiali", "file", ACCENT, subjectType, false, itemId);
        hasRows |= addResourceArray(card, item.optJSONArray("distanceLinks"), "Havola", "link", EMERALD, subjectType, true, itemId);
        hasRows |= addResourceArray(card, item.optJSONArray("subjectLinks"), "Havola", "link", EMERALD, subjectType, false, itemId);
        hasRows |= addResourceArray(card, item.optJSONArray("distanceScorms"), "SCORM", "scorm", EMERALD, subjectType, true, itemId);
        hasRows |= addResourceArray(card, item.optJSONArray("distanceTests"), "Test", "test", AMBER, subjectType, true, itemId);

        if (!hasRows) {
            TextView empty = new TextView(this);
            empty.setText("Bu mavzuda hozircha material yo'q");
            empty.setTextColor(TEXT_DIM);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            empty.setPadding(0, dp(8), 0, dp(2));
            card.addView(empty);
        }

        LinearLayout.LayoutParams cLp = topMarginLp(0);
        cLp.bottomMargin = dp(10);
        contentContainer.addView(card, cLp);
    }

    private boolean addResourceArray(LinearLayout card, JSONArray arr, String fallback, String kind, int accent, String subjectType, boolean isDistance, int itemId) {
        if (arr == null || arr.length() == 0) return false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj == null) continue;
            int id = obj.optInt("id", 0);
            String title = obj.optString("title", obj.optString("name", obj.optString("file_name", fallback)));
            String ext = obj.optString("ext", obj.optString("file_extension", "")).trim();
            String directUrl = obj.optString("url", obj.optString("link", ""));
            boolean done = obj.optBoolean("completed", obj.optBoolean("is_completed", false)) || obj.optInt("is_watched", 0) == 1;

            String subtitle;
            if ("video".equals(kind)) subtitle = !ext.isEmpty() ? "Video • " + ext.toUpperCase() : Lang.t(this, "Ilovada ko'rish", "Watch in app");
            else if ("file".equals(kind)) subtitle = !ext.isEmpty() ? "Hujjat • " + ext.toUpperCase() : Lang.t(this, "Faylni ochish", "Open file");
            else if ("test".equals(kind)) subtitle = done ? Lang.t(this, "Bajarilgan", "Completed") : Lang.t(this, "Testni boshlash", "Start test");
            else subtitle = fallback;

            int iconRes = R.drawable.ic_file;
            if ("video".equals(kind)) iconRes = R.drawable.ic_play;
            else if ("test".equals(kind)) iconRes = R.drawable.ic_award;
            else if ("scorm".equals(kind) || "link".equals(kind)) iconRes = R.drawable.ic_book;

            card.addView(makeDivider(), topMarginLp(dp(8)));
            card.addView(makeResourceRow(title, subtitle, iconRes, accent, done, v -> {
                if ("video".equals(kind)) {
                    if (isDistance) requestStreamOrDownload(true, id, subjectType, title);
                    else openInAppVideo("https://lms.tmci.uz/student/my-course/calendar/resource/view-video/" + subjectType + "-" + id, title, id, subjectType);
                } else if ("file".equals(kind)) {
                    if (isDistance) requestStreamOrDownload(false, id, subjectType, title);
                    else openExternal("https://lms.tmci.uz/student/my-course/calendar/resource/file-download/" + subjectType + "-" + id);
                } else if ("scorm".equals(kind)) {
                    openWeb("https://lms.tmci.uz/distance/scorm/play/" + id + "?semester_id=" + semesterId + "&subject_type=" + subjectType, true);
                } else if ("test".equals(kind)) {
                    Intent ti = new Intent(this, TestActivity.class); ti.putExtra("url", "https://lms.tmci.uz/student/my-course/calendar/" + itemId + "/test/" + id); ti.putExtra("title", title); startActivity(ti);
                } else if (!directUrl.isEmpty()) {
                    openExternal(directUrl);
                }
            }));
        }
        return true;
    }

    private void requestStreamOrDownload(boolean isStream, int resourceId, String subjectType, String title) {
        Toast.makeText(this, isStream ? "Video ochilmoqda..." : "Fayl tayyorlanmoqda...", Toast.LENGTH_SHORT).show();
        executor.execute(() -> {
            try {
                String endpoint = isStream
                        ? "https://lms.tmci.uz/student/my-course/calendar/resource/stream"
                        : "https://lms.tmci.uz/student/my-course/calendar/resource/download";
                String body = "_token=" + enc(csrfToken)
                        + "&resource_id=" + resourceId
                        + "&semester_id=" + enc(semesterId)
                        + "&subject_type=" + enc(subjectType)
                        + "&type=" + (isStream ? "video" : "file");

                String raw = httpPost(endpoint, body);
                JSONObject json = new JSONObject(raw);
                String targetUrl = json.optString("url", json.optString("hls_url", ""));
                main.post(() -> {
                    if (!targetUrl.isEmpty()) {
                        if (isStream) openInAppVideo(targetUrl, title, resourceId, subjectType);
                        else openExternal(targetUrl);
                    } else {
                        Toast.makeText(this, "Havola topilmadi, web ko'rinishda ochilmoqda", Toast.LENGTH_SHORT).show();
                        openWeb(courseUrl, true);
                    }
                });
            } catch (Exception e) {
                main.post(() -> Toast.makeText(this, "Xatolik: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void openInAppVideo(String url, String title, int resourceId, String subjectType) {
        Intent i = new Intent(this, VideoPlayerActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", title);
        i.putExtra("resource_id", resourceId);
        i.putExtra("semester_id", semesterId);
        i.putExtra("subject_id", subjectId);
        i.putExtra("subject_type", subjectType);
        i.putExtra("csrf_token", csrfToken);
        startActivity(i);
    }

    private void renderGeneralCard(List<GeneralItem> items) {
        if (items == null || items.isEmpty()) return;

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(BG_CARD, dp(18), BORDER, dp(1)));
        card.setPadding(dp(14), dp(14), dp(14), dp(12));

        TextView head = new TextView(this);
        head.setText(Lang.t(this, "UMUMIY MATERIALLAR", "GENERAL MATERIALS"));
        head.setTextColor(TEXT_DIM);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        head.setTypeface(null, Typeface.BOLD);
        card.addView(head);

        for (GeneralItem g : items) {
            card.addView(makeDivider(), topMarginLp(dp(8)));
            card.addView(makeResourceRow(g.title, "Umumiy fayl", R.drawable.ic_file, ACCENT, false, v -> {
                if (!g.href.isEmpty() && g.href.startsWith("http")) openExternal(g.href);
                else openWeb(courseUrl, true);
            }));
        }

        LinearLayout.LayoutParams cLp = topMarginLp(dp(6));
        cLp.bottomMargin = dp(12);
        contentContainer.addView(card, cLp);
    }

    private LinearLayout makeResourceRow(String title, String subtitle, int iconRes, int accent, boolean completed, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(10), dp(2), dp(6));
        row.setOnClickListener(onClick);

        LinearLayout iconWrap = new LinearLayout(this);
        iconWrap.setGravity(Gravity.CENTER);
        iconWrap.setBackground(roundRect(Color.argb(38, Color.red(accent), Color.green(accent), Color.blue(accent)), dp(10), 0, 0));
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(accent);
        iconWrap.addView(iv, new LinearLayout.LayoutParams(dp(18), dp(18)));
        row.addView(iconWrap, new LinearLayout.LayoutParams(dp(36), dp(36)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMargins(dp(12), 0, dp(8), 0);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setMaxLines(2);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(subtitle);
        tvSub.setTextColor(TEXT_DIM);
        tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        texts.addView(tvSub);

        row.addView(texts, tLp);

        if (completed) {
            ImageView check = new ImageView(this);
            check.setImageResource(R.drawable.ic_check);
            check.setColorFilter(EMERALD);
            row.addView(check, new LinearLayout.LayoutParams(dp(18), dp(18)));
        } else {
            ImageView chev = new ImageView(this);
            chev.setImageResource(R.drawable.ic_chevron);
            chev.setColorFilter(TEXT_DIM);
            row.addView(chev, new LinearLayout.LayoutParams(dp(16), dp(16)));
        }

        return row;
    }

    private List<GeneralItem> parseGeneralMaterials(Document doc) {
        List<GeneralItem> list = new ArrayList<>();
        Elements links = doc.select("aside section ul li a[data-resource_id], aside section ul li a[href]");
        for (Element a : links) {
            String text = a.text().trim();
            String href = a.attr("abs:href");
            if (!text.isEmpty() && !text.equals("#")) {
                list.add(new GeneralItem(text, href));
            }
        }
        return list;
    }

    private void openWeb(String url, boolean forceWeb) {
        Intent i = new Intent(this, PortalActivity.class);
        i.putExtra("url", url);
        i.putExtra("force_web", forceWeb);
        startActivity(i);
    }

    private void openExternal(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            openWeb(url, true);
        }
    }

    private String httpGet(String urlStr, boolean isJson) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        String cookies = CookieManager.getInstance().getCookie(urlStr);
        if (cookies != null) conn.setRequestProperty("Cookie", cookies);
        conn.setRequestProperty("Accept", isJson ? "application/json" : "text/html");
        conn.setRequestProperty("X-Requested-With", isJson ? "XMLHttpRequest" : "");
        return readConn(conn);
    }

    private String httpPost(String urlStr, String formBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        String cookies = CookieManager.getInstance().getCookie(urlStr);
        if (cookies != null) conn.setRequestProperty("Cookie", cookies);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("X-Requested-With", "XMLHttpRequest");
        if (!csrfToken.isEmpty()) conn.setRequestProperty("X-CSRF-TOKEN", csrfToken);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(formBody.getBytes(StandardCharsets.UTF_8));
        }
        return readConn(conn);
    }

    private String readConn(HttpURLConnection conn) throws Exception {
        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }

    private LinearLayout makeActionPill(String label, int iconRes, int bg, int fg, View.OnClickListener listener) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(12), dp(10), dp(12), dp(10));
        pill.setBackground(roundRect(bg, dp(14), bg == BG_CARD ? BORDER : 0, bg == BG_CARD ? dp(1) : 0));
        pill.setOnClickListener(listener);

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(fg);
        pill.addView(iv, new LinearLayout.LayoutParams(dp(16), dp(16)));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        pill.addView(tv, lp);
        return pill;
    }

    private LinearLayout makeKpiTile(String label, String value, int accent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(8), dp(10), dp(8), dp(10));
        box.setBackground(roundRect(BG_SOFT, dp(12), 0, 0));

        TextView val = new TextView(this);
        val.setText(value);
        val.setTextColor(accent);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        val.setTypeface(null, Typeface.BOLD);
        box.addView(val);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(TEXT_DIM);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        box.addView(lbl);
        return box;
    }

    private View makeProgressBar(int percent, int color) {
        LinearLayout track = new LinearLayout(this);
        track.setBackground(roundRect(BG_SOFT, dp(99), 0, 0));
        track.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(7)));
        View fill = new View(this);
        fill.setBackground(roundRect(color, dp(99), 0, 0));
        float w = Math.max(0f, Math.min(100f, percent));
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w));
        View rest = new View(this);
        track.addView(rest, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 100f - w));
        return track;
    }

    private View makeDivider() {
        View v = new View(this);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private GradientDrawable roundRect(int fill, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (strokeWidth > 0) d.setStroke(strokeWidth, strokeColor);
        return d;
    }

    private LinearLayout.LayoutParams topMarginLp(int m) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = m;
        return lp;
    }

    private LinearLayout.LayoutParams weightLp(int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(left, 0, right, 0);
        return lp;
    }

    private String translateTab(String key) {
        switch (key) {
            case "lecture": return Lang.t(this, "Leksiya", "Lecture");
            case "practice": return Lang.t(this, "Amaliyot", "Practice");
            case "lab": return Lang.t(this, "Laboratoriya", "Lab");
            case "tutorial": return "Tutorial";
            default: return key;
        }
    }

    private String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private static class GeneralItem {
        final String title;
        final String href;
        GeneralItem(String t, String h) { title = t; href = h; }
    }
}