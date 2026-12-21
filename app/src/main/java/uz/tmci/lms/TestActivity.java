package uz.tmci.lms;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TestActivity extends Activity {

    private static final int BG_DARK = Color.parseColor("#09090D");
    private static final int BG_CARD = Color.parseColor("#13131C");
    private static final int BG_SOFT = Color.parseColor("#1C1C28");
    private static final int BORDER = Color.parseColor("#252536");
    private static final int ACCENT = Color.parseColor("#F43F5E");
    private static final int ACCENT_SOFT = Color.parseColor("#33F43F5E");
    private static final int EMERALD = Color.parseColor("#10B981");
    private static final int AMBER = Color.parseColor("#F59E0B");
    private static final int TEXT = Color.parseColor("#F8FAFC");
    private static final int TEXT_DIM = Color.parseColor("#94A3B8");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private String baseUrl = "";
    private String viewUrl = "";
    private String submitUrl = "";
    private String csrfToken = "";
    private String testTitle = "Test";
    private boolean inExamMode = false;

    private List<Question> questions = new ArrayList<>();
    private Map<Integer, String> selectedAnswers = new HashMap<>();
    private int currentIndex = 0;
    private CountDownTimer timer;

    private LinearLayout contentContainer;
    private LinearLayout bottomBar;
    private TextView titleView;
    private TextView timerPill;
    private ProgressBar loader;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(BG_DARK);
        getWindow().setNavigationBarColor(BG_DARK);

        String url = getIntent().getStringExtra("url");
        if (url == null || url.isEmpty()) {
            finish();
            return;
        }
        String t = getIntent().getStringExtra("title");
        if (t != null && !t.trim().isEmpty()) testTitle = t.trim();

        baseUrl = url.replaceAll("/view/?$", "");
        viewUrl = baseUrl + "/view";
        submitUrl = viewUrl;

        buildShell();
        if (url.endsWith("/view") || url.endsWith("/view/")) {
            loadExam(url);
        } else {
            loadOverview(baseUrl);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelTimer();
        executor.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        if (inExamMode) {
            new AlertDialog.Builder(this)
                    .setTitle("Testdan chiqasizmi?")
                    .setMessage("Javoblar hali topshirilmadi. Chiqishni xohlaysizmi?")
                    .setPositiveButton("Chiqish", (d, w) -> {
                        cancelTimer();
                        loadOverview(baseUrl);
                    })
                    .setNegativeButton("Davom etish", null)
                    .show();
        } else {
            super.onBackPressed();
        }
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);

        // Top Bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(14), dp(12), dp(14), dp(10));
        top.setBackgroundColor(BG_CARD);

        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_chevron);
        back.setRotation(180f);
        back.setColorFilter(TEXT);
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setBackground(roundRect(BG_DARK, dp(12), BORDER, dp(1)));
        back.setOnClickListener(v -> onBackPressed());
        top.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));

        titleView = new TextView(this);
        titleView.setText(testTitle);
        titleView.setTextColor(TEXT);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setMaxLines(1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMargins(dp(12), 0, dp(10), 0);
        top.addView(titleView, tLp);

        timerPill = new TextView(this);
        timerPill.setVisibility(View.GONE);
        timerPill.setTextColor(AMBER);
        timerPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        timerPill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        timerPill.setPadding(dp(10), dp(6), dp(10), dp(6));
        timerPill.setBackground(roundRect(Color.parseColor("#26F59E0B"), dp(99), AMBER, dp(1)));
        top.addView(timerPill);

        root.addView(top);

        loader = new ProgressBar(this);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        lLp.gravity = Gravity.CENTER_HORIZONTAL;
        lLp.topMargin = dp(48);
        root.addView(loader, lLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        contentContainer = new LinearLayout(this);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setPadding(dp(16), dp(14), dp(16), dp(28));
        scroll.addView(contentContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(BG_CARD);
        bottomBar.setPadding(dp(14), dp(10), dp(14), dp(14));
        bottomBar.setVisibility(View.GONE);
        root.addView(bottomBar);

        setContentView(root);
    }

    private void loadOverview(String url) {
        inExamMode = false;
        cancelTimer();
        timerPill.setVisibility(View.GONE);
        bottomBar.setVisibility(View.GONE);
        loader.setVisibility(View.VISIBLE);
        contentContainer.removeAllViews();

        executor.execute(() -> {
            try {
                String html = httpGet(url);
                Document doc = Jsoup.parse(html, url);

                Element meta = doc.selectFirst("meta[name=csrf-token]");
                if (meta != null) csrfToken = meta.attr("content");

                Element h1 = doc.selectFirst("main#sp-main h1, h1");
                String pageTitle = h1 != null ? h1.text().trim() : testTitle;

                List<KV> infoRows = new ArrayList<>();
                for (Element row : doc.select("section.sp-card dl div")) {
                    Element dt = row.selectFirst("dt");
                    Element dd = row.selectFirst("dd");
                    if (dt != null && dd != null) {
                        infoRows.add(new KV(dt.text().trim(), dd.text().trim()));
                    }
                }

                List<Attempt> attempts = new ArrayList<>();
                String startHref = viewUrl;
                for (Element art : doc.select("article.sp-card")) {
                    Element h3 = art.selectFirst("h3");
                    Element chip = art.selectFirst(".sp-chip");
                    Element score = art.selectFirst("p");
                    List<KV> metaList = new ArrayList<>();
                    for (Element row : art.select("dl div")) {
                        Element dt = row.selectFirst("dt");
                        Element dd = row.selectFirst("dd");
                        if (dt != null && dd != null) {
                            metaList.add(new KV(dt.text().trim(), dd.text().trim()));
                        }
                    }
                    Element btn = art.selectFirst("a[href*='/view']");
                    if (btn != null && !btn.attr("abs:href").isEmpty()) {
                        startHref = btn.attr("abs:href");
                    }
                    attempts.add(new Attempt(
                            h3 != null ? h3.text().trim() : "Urinish",
                            chip != null ? chip.text().trim() : "",
                            score != null ? score.text().trim() : "",
                            metaList
                    ));
                }

                Element anyStart = doc.selectFirst("main#sp-main a[href*='/view']");
                if (anyStart != null && !anyStart.attr("abs:href").isEmpty()) {
                    startHref = anyStart.attr("abs:href");
                }

                final String finalStart = startHref;
                main.post(() -> {
                    loader.setVisibility(View.GONE);
                    titleView.setText(pageTitle);
                    renderOverview(infoRows, attempts, finalStart);
                });
            } catch (Exception e) {
                main.post(() -> {
                    loader.setVisibility(View.GONE);
                    showError("Test ma'lumotlarini yuklab bo'lmadi: " + e.getMessage());
                });
            }
        });
    }

    private void renderOverview(List<KV> infoRows, List<Attempt> attempts, String startHref) {
        contentContainer.removeAllViews();

        // Start / Retake CTA at top
        TextView startBtn = makePrimaryButton("Yangi urinishni boshlash");
        startBtn.setOnClickListener(v -> loadExam(startHref));
        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctaLp.bottomMargin = dp(14);
        contentContainer.addView(startBtn, ctaLp);

        // Info card
        if (!infoRows.isEmpty()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(roundRect(BG_CARD, dp(18), BORDER, dp(1)));
            card.setPadding(dp(16), dp(14), dp(16), dp(10));

            TextView head = new TextView(this);
            head.setText("TEST MA'LUMOTLARI");
            head.setTextColor(TEXT_DIM);
            head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            head.setTypeface(null, Typeface.BOLD);
            card.addView(head);

            for (KV kv : infoRows) {
                card.addView(makeDivider(), topMarginLp(dp(10)));
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, dp(8), 0, dp(4));

                TextView k = new TextView(this);
                k.setText(kv.k);
                k.setTextColor(TEXT_DIM);
                k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView v = new TextView(this);
                v.setText(kv.v);
                v.setTextColor(TEXT);
                v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                row.addView(v);
                card.addView(row);
            }
            LinearLayout.LayoutParams cLp = topMarginLp(0);
            cLp.bottomMargin = dp(14);
            contentContainer.addView(card, cLp);
        }

        // Attempt history
        if (!attempts.isEmpty()) {
            TextView hist = new TextView(this);
            hist.setText("URINISHLAR TARIXI");
            hist.setTextColor(TEXT_DIM);
            hist.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            hist.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams hLp = topMarginLp(dp(4));
            hLp.bottomMargin = dp(8);
            contentContainer.addView(hist, hLp);

            for (Attempt a : attempts) {
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackground(roundRect(BG_CARD, dp(18), BORDER, dp(1)));
                card.setPadding(dp(16), dp(14), dp(16), dp(14));

                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);

                TextView t = new TextView(this);
                t.setText(a.title);
                t.setTextColor(TEXT);
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                t.setTypeface(null, Typeface.BOLD);
                top.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                if (!a.status.isEmpty()) {
                    boolean passed = a.status.toLowerCase().contains("tgan") && !a.status.toLowerCase().contains("magan");
                    int sc = passed ? EMERALD : ACCENT;
                    TextView chip = new TextView(this);
                    chip.setText(a.status);
                    chip.setTextColor(sc);
                    chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                    chip.setTypeface(null, Typeface.BOLD);
                    chip.setPadding(dp(10), dp(4), dp(10), dp(4));
                    chip.setBackground(roundRect(Color.argb(38, Color.red(sc), Color.green(sc), Color.blue(sc)), dp(99), 0, 0));
                    top.addView(chip);
                }
                card.addView(top);

                if (!a.score.isEmpty()) {
                    TextView sv = new TextView(this);
                    sv.setText(a.score);
                    sv.setTextColor(ACCENT);
                    sv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
                    sv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                    sv.setPadding(0, dp(6), 0, dp(4));
                    card.addView(sv);
                }

                for (KV kv : a.meta) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setPadding(0, dp(3), 0, dp(2));
                    TextView k = new TextView(this);
                    k.setText(kv.k);
                    k.setTextColor(TEXT_DIM);
                    k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    TextView v = new TextView(this);
                    v.setText(kv.v);
                    v.setTextColor(TEXT);
                    v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                    v.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
                    row.addView(v);
                    card.addView(row);
                }

                LinearLayout.LayoutParams cLp = topMarginLp(0);
                cLp.bottomMargin = dp(10);
                contentContainer.addView(card, cLp);
            }
        }
    }

    private void loadExam(String url) {
        inExamMode = true;
        loader.setVisibility(View.VISIBLE);
        contentContainer.removeAllViews();
        bottomBar.setVisibility(View.GONE);
        questions.clear();
        selectedAnswers.clear();
        currentIndex = 0;

        executor.execute(() -> {
            try {
                String html = httpGet(url);
                Document doc = Jsoup.parse(html, url);

                Element form = doc.selectFirst("form#finalTestForm");
                if (form == null) {
                    // Maybe redirected back to overview
                    main.post(() -> loadOverview(baseUrl));
                    return;
                }

                String action = form.attr("abs:action");
                if (!action.isEmpty()) submitUrl = action;

                Element tokenEl = form.selectFirst("input[name=_token]");
                if (tokenEl != null) csrfToken = tokenEl.attr("value");
                else {
                    Element meta = doc.selectFirst("meta[name=csrf-token]");
                    if (meta != null) csrfToken = meta.attr("content");
                }

                // Parse timer seconds
                long timerSeconds = 20 * 60;
                Element timerEl = doc.selectFirst("[data-exam=timer]");
                if (timerEl != null) {
                    String[] parts = timerEl.text().trim().split(":");
                    if (parts.length == 2) {
                        try {
                            timerSeconds = Integer.parseInt(parts[0]) * 60L + Integer.parseInt(parts[1]);
                        } catch (Exception ignored) {}
                    }
                }

                // Parse questions
                for (Element qEl : form.select("div[data-question]")) {
                    int num = 0;
                    try { num = Integer.parseInt(qEl.attr("data-question").trim()); } catch (Exception ignored) {}
                    Element textEl = qEl.selectFirst("div[id^=sp-q][id$=-text], .sp-prose");
                    String qText = textEl != null ? textEl.text().trim() : "Savol " + num;

                    List<Option> opts = new ArrayList<>();
                    for (Element lbl : qEl.select("label")) {
                        Element input = lbl.selectFirst("input[type=radio], input[type=checkbox]");
                        if (input == null) continue;
                        String name = input.attr("name");
                        String value = input.attr("value");
                        Elements spans = lbl.select("span");
                        String letter = spans.size() >= 1 ? spans.get(0).text().trim() : "";
                        Element prose = lbl.selectFirst(".sp-prose");
                        String optText = prose != null ? prose.text().trim() : lbl.text().trim();
                        opts.add(new Option(letter, optText, name, value));
                    }
                    questions.add(new Question(num, qText, opts));
                }

                final long finalSeconds = timerSeconds;
                main.post(() -> {
                    loader.setVisibility(View.GONE);
                    if (questions.isEmpty()) {
                        showError("Savollar topilmadi.");
                        return;
                    }
                    startTimer(finalSeconds);
                    bottomBar.setVisibility(View.VISIBLE);
                    renderQuestion();
                });
            } catch (Exception e) {
                main.post(() -> {
                    loader.setVisibility(View.GONE);
                    showError("Testni yuklab bo'lmadi: " + e.getMessage());
                });
            }
        });
    }

    private void renderQuestion() {
        contentContainer.removeAllViews();
        Question q = questions.get(currentIndex);

        // Progress strip
        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView pos = new TextView(this);
        pos.setText((currentIndex + 1) + " / " + questions.size() + " savol");
        pos.setTextColor(ACCENT);
        pos.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pos.setTypeface(null, Typeface.BOLD);
        metaRow.addView(pos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView ansCount = new TextView(this);
        ansCount.setText("Javob: " + selectedAnswers.size() + "/" + questions.size());
        ansCount.setTextColor(TEXT_DIM);
        ansCount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        metaRow.addView(ansCount);
        contentContainer.addView(metaRow);

        // Question selector pills
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pills.setPadding(0, dp(10), 0, dp(14));
        for (int i = 0; i < questions.size(); i++) {
            final int idx = i;
            boolean isCur = i == currentIndex;
            boolean isAns = selectedAnswers.containsKey(i);
            TextView p = new TextView(this);
            p.setText(String.valueOf(i + 1));
            p.setGravity(Gravity.CENTER);
            p.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            p.setTypeface(null, Typeface.BOLD);
            int bg = isAns ? ACCENT : (isCur ? BG_SOFT : BG_CARD);
            int border = isCur ? ACCENT : (isAns ? ACCENT : BORDER);
            p.setTextColor((isAns || isCur) ? TEXT : TEXT_DIM);
            p.setBackground(roundRect(bg, dp(10), border, isCur ? dp(2) : dp(1)));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(38), dp(38));
            pLp.rightMargin = dp(8);
            p.setOnClickListener(v -> {
                currentIndex = idx;
                renderQuestion();
            });
            pills.addView(p, pLp);
        }
        hsv.addView(pills);
        contentContainer.addView(hsv);

        // Question card
        LinearLayout qCard = new LinearLayout(this);
        qCard.setOrientation(LinearLayout.VERTICAL);
        qCard.setBackground(roundRect(BG_CARD, dp(20), BORDER, dp(1)));
        qCard.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView qText = new TextView(this);
        qText.setText(q.text);
        qText.setTextColor(TEXT);
        qText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        qText.setTypeface(null, Typeface.BOLD);
        qText.setLineSpacing(dp(4), 1.0f);
        qCard.addView(qText);

        LinearLayout.LayoutParams qLp = topMarginLp(0);
        qLp.bottomMargin = dp(14);
        contentContainer.addView(qCard, qLp);

        // Options
        String currentVal = selectedAnswers.get(currentIndex);
        for (Option opt : q.options) {
            boolean selected = opt.value.equals(currentVal);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(14), dp(14), dp(14));
            row.setBackground(roundRect(selected ? ACCENT_SOFT : BG_CARD, dp(16), selected ? ACCENT : BORDER, selected ? dp(2) : dp(1)));
            row.setOnClickListener(v -> {
                selectedAnswers.put(currentIndex, opt.value);
                renderQuestion();
            });

            TextView badge = new TextView(this);
            badge.setText(opt.letter.isEmpty() ? "•" : opt.letter);
            badge.setGravity(Gravity.CENTER);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            badge.setTypeface(null, Typeface.BOLD);
            badge.setTextColor(selected ? TEXT : TEXT_DIM);
            badge.setBackground(roundRect(selected ? ACCENT : BG_SOFT, dp(99), 0, 0));
            row.addView(badge, new LinearLayout.LayoutParams(dp(32), dp(32)));

            TextView ot = new TextView(this);
            ot.setText(opt.text);
            ot.setTextColor(TEXT);
            ot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            oLp.leftMargin = dp(12);
            row.addView(ot, oLp);

            LinearLayout.LayoutParams rLp = topMarginLp(0);
            rLp.bottomMargin = dp(10);
            contentContainer.addView(row, rLp);
        }

        // Bottom controls
        bottomBar.removeAllViews();
        TextView prev = makeSecondaryButton("Oldingi");
        prev.setEnabled(currentIndex > 0);
        prev.setAlpha(currentIndex > 0 ? 1f : 0.4f);
        prev.setOnClickListener(v -> {
            if (currentIndex > 0) {
                currentIndex--;
                renderQuestion();
            }
        });
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pLp.rightMargin = dp(6);
        bottomBar.addView(prev, pLp);

        if (currentIndex < questions.size() - 1) {
            TextView next = makePrimaryButton("Keyingi savol");
            next.setOnClickListener(v -> {
                currentIndex++;
                renderQuestion();
            });
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
            nLp.leftMargin = dp(6);
            bottomBar.addView(next, nLp);
        } else {
            TextView submit = makePrimaryButton("Testni topshirish");
            submit.setBackground(roundRect(EMERALD, dp(14), 0, 0));
            submit.setOnClickListener(v -> confirmSubmit());
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
            sLp.leftMargin = dp(6);
            bottomBar.addView(submit, sLp);
        }
    }

    private void confirmSubmit() {
        new AlertDialog.Builder(this)
                .setTitle("Testni topshirasizmi?")
                .setMessage(questions.size() + " ta savoldan " + selectedAnswers.size() + " tasiga javob berdingiz. Topshirgandan keyin o'zgartirib bo'lmaydi.")
                .setPositiveButton("Topshirish", (d, w) -> submitAnswers())
                .setNegativeButton("Bekor qilish", null)
                .show();
    }

    private void submitAnswers() {
        cancelTimer();
        bottomBar.setVisibility(View.GONE);
        loader.setVisibility(View.VISIBLE);
        contentContainer.removeAllViews();

        executor.execute(() -> {
            try {
                StringBuilder body = new StringBuilder();
                body.append("_token=").append(enc(csrfToken));
                for (int i = 0; i < questions.size(); i++) {
                    String val = selectedAnswers.get(i);
                    if (val == null) continue;
                    Question q = questions.get(i);
                    String name = q.options.isEmpty() ? ("answers[" + q.number + "][]") : q.options.get(0).name;
                    body.append("&").append(enc(name)).append("=").append(enc(val));
                }

                httpPost(submitUrl, body.toString());
                main.post(() -> {
                    Toast.makeText(this, "Test topshirildi ✓", Toast.LENGTH_SHORT).show();
                    loadOverview(baseUrl);
                });
            } catch (Exception e) {
                main.post(() -> {
                    loader.setVisibility(View.GONE);
                    showError("Topshirishda xatolik: " + e.getMessage());
                });
            }
        });
    }

    private void startTimer(long seconds) {
        cancelTimer();
        timerPill.setVisibility(View.VISIBLE);
        timer = new CountDownTimer(Math.max(1000L, seconds * 1000L), 1000L) {
            @Override
            public void onTick(long ms) {
                long s = ms / 1000L;
                long m = s / 60L;
                long r = s % 60L;
                timerPill.setText(String.format(Locale.US, "%02d:%02d", m, r));
                if (s < 120) {
                    timerPill.setTextColor(ACCENT);
                    timerPill.setBackground(roundRect(ACCENT_SOFT, dp(99), ACCENT, dp(1)));
                }
            }

            @Override
            public void onFinish() {
                timerPill.setText("00:00");
                Toast.makeText(TestActivity.this, "Vaqt tugadi! Test topshirilmoqda...", Toast.LENGTH_LONG).show();
                submitAnswers();
            }
        }.start();
    }

    private void cancelTimer() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    private void showError(String msg) {
        TextView tv = new TextView(this);
        tv.setText(msg);
        tv.setTextColor(TEXT_DIM);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setPadding(dp(12), dp(20), dp(12), dp(12));
        contentContainer.addView(tv);

        TextView retry = makeSecondaryButton("Web ko'rinishda ochish");
        retry.setOnClickListener(v -> {
            Intent i = new Intent(this, PortalActivity.class);
            i.putExtra("url", baseUrl);
            i.putExtra("force_web", true);
            startActivity(i);
            finish();
        });
        contentContainer.addView(retry, topMarginLp(dp(8)));
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        String cookies = CookieManager.getInstance().getCookie(urlStr);
        if (cookies != null) conn.setRequestProperty("Cookie", cookies);
        conn.setRequestProperty("Accept", "text/html");
        return readConn(conn);
    }

    private String httpPost(String urlStr, String formBody) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        String cookies = CookieManager.getInstance().getCookie(urlStr);
        if (cookies != null) conn.setRequestProperty("Cookie", cookies);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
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

    private TextView makePrimaryButton(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(TEXT);
        btn.setGravity(Gravity.CENTER);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setPadding(dp(16), dp(14), dp(16), dp(14));
        btn.setBackground(roundRect(ACCENT, dp(14), 0, 0));
        return btn;
    }

    private TextView makeSecondaryButton(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(TEXT);
        btn.setGravity(Gravity.CENTER);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setPadding(dp(14), dp(14), dp(14), dp(14));
        btn.setBackground(roundRect(BG_SOFT, dp(14), BORDER, dp(1)));
        return btn;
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
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = m;
        return lp;
    }

    private String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private static class KV {
        final String k, v;
        KV(String k, String v) { this.k = k; this.v = v; }
    }

    private static class Attempt {
        final String title, status, score;
        final List<KV> meta;
        Attempt(String t, String s, String sc, List<KV> m) { title = t; status = s; score = sc; meta = m; }
    }

    private static class Option {
        final String letter, text, name, value;
        Option(String l, String t, String n, String v) { letter = l; text = t; name = n; value = v; }
    }

    private static class Question {
        final int number;
        final String text;
        final List<Option> options;
        Question(int n, String t, List<Option> o) { number = n; text = t; options = o; }
    }
}