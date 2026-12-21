package uz.tmci.lms;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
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
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VideoPlayerActivity extends Activity {

    private static final int BG_DARK = Color.parseColor("#09090D");
    private static final int BG_CARD = Color.parseColor("#13131C");
    private static final int BORDER = Color.parseColor("#252536");
    private static final int TEXT = Color.parseColor("#F8FAFC");
    private static final int TEXT_DIM = Color.parseColor("#94A3B8");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private VideoView videoView;
    private WebView webFallback;
    private ProgressBar loader;
    private String videoUrl = "";
    private String title = "Video dars";
    private String csrfToken = "";
    private int resourceId = 0;
    private String semesterId = "24";
    private String subjectType = "lecture";
    private String subjectId = "";
    private boolean switchedToWeb = false;
    private boolean sentCompleted = false;
    private int lastDurationSec = 0;
    private int lastPositionSec = 0;

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            if (!switchedToWeb && videoView != null) {
                try {
                    if (videoView.isPlaying()) {
                        lastPositionSec = videoView.getCurrentPosition() / 1000;
                        lastDurationSec = Math.max(lastDurationSec, videoView.getDuration() / 1000);
                        int pct = lastDurationSec > 0 ? Math.min(100, (lastPositionSec * 100) / lastDurationSec) : 0;
                        sendProgress(lastPositionSec, lastDurationSec, pct, pct >= 90);
                    }
                } catch (Exception ignored) {}
            }
            handler.postDelayed(this, 15000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(BG_DARK);
        getWindow().setNavigationBarColor(BG_DARK);

        videoUrl = getIntent().getStringExtra("url");
        String t = getIntent().getStringExtra("title");
        if (t != null && !t.trim().isEmpty()) title = t.trim();
        csrfToken = safeStr(getIntent().getStringExtra("csrf_token"));
        resourceId = getIntent().getIntExtra("resource_id", 0);
        semesterId = safeStr(getIntent().getStringExtra("semester_id"));
        if (semesterId.isEmpty()) semesterId = "24";
        subjectId = safeStr(getIntent().getStringExtra("subject_id"));
        subjectType = safeStr(getIntent().getStringExtra("subject_type"));
        if (subjectType.isEmpty()) subjectType = "lecture";

        if (videoUrl == null || videoUrl.isEmpty()) {
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(14), dp(12), dp(14), dp(12));
        top.setBackgroundColor(BG_CARD);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(BG_DARK);
        btnBg.setCornerRadius(dp(12));
        btnBg.setStroke(dp(1), BORDER);

        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_chevron);
        back.setRotation(180f);
        back.setColorFilter(TEXT);
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setBackground(btnBg);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(dp(40), dp(40)));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMargins(dp(12), 0, dp(8), 0);
        top.addView(tvTitle, tLp);

        TextView modeBtn = new TextView(this);
        modeBtn.setText("HTML5");
        modeBtn.setTextColor(TEXT_DIM);
        modeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        modeBtn.setTypeface(null, Typeface.BOLD);
        modeBtn.setPadding(dp(10), dp(7), dp(10), dp(7));
        modeBtn.setBackground(btnBg);
        modeBtn.setOnClickListener(v -> playInWebView());
        top.addView(modeBtn);

        root.addView(top);

        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);

        videoView = new VideoView(this);
        stage.addView(videoView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        loader = new ProgressBar(this);
        stage.addView(loader, new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER));

        webFallback = new WebView(this);
        webFallback.setVisibility(View.GONE);
        webFallback.setBackgroundColor(Color.BLACK);
        stage.addView(webFallback, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        if (videoUrl.toLowerCase().contains(".m3u8") || videoUrl.contains("/view-video/")) {
            playInWebView();
        } else {
            playNative();
        }
        handler.postDelayed(progressTicker, 15000);
    }

    private void playNative() {
        MediaController mc = new MediaController(this);
        mc.setAnchorView(videoView);
        videoView.setMediaController(mc);

        videoView.setOnPreparedListener(mp -> {
            loader.setVisibility(View.GONE);
            lastDurationSec = Math.max(0, mp.getDuration() / 1000);
            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
            videoView.start();
        });

        videoView.setOnCompletionListener(mp -> {
            sentCompleted = true;
            sendProgress(lastDurationSec, lastDurationSec, 100, true);
            Toast.makeText(this, "Video yakunlandi ✓", Toast.LENGTH_SHORT).show();
        });

        videoView.setOnErrorListener((mp, what, extra) -> {
            if (!switchedToWeb) playInWebView();
            else {
                loader.setVisibility(View.GONE);
                Toast.makeText(this, "Videoni ochib bo'lmadi", Toast.LENGTH_SHORT).show();
            }
            return true;
        });

        try {
            Map<String, String> headers = new HashMap<>();
            String cookies = CookieManager.getInstance().getCookie(videoUrl);
            if (cookies == null || cookies.isEmpty()) {
                cookies = CookieManager.getInstance().getCookie("https://lms.tmci.uz");
            }
            if (cookies != null && !cookies.isEmpty()) headers.put("Cookie", cookies);
            headers.put("Referer", "https://lms.tmci.uz/");
            videoView.setVideoURI(Uri.parse(videoUrl), headers);
            videoView.requestFocus();
        } catch (Exception e) {
            playInWebView();
        }
    }

    private void playInWebView() {
        if (switchedToWeb) return;
        switchedToWeb = true;
        try { videoView.stopPlayback(); } catch (Exception ignored) {}
        videoView.setVisibility(View.GONE);
        loader.setVisibility(View.GONE);
        webFallback.setVisibility(View.VISIBLE);

        WebSettings s = webFallback.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webFallback, true);
        }
        webFallback.setWebChromeClient(new WebChromeClient());

        if (videoUrl.contains("/view-video/") || videoUrl.contains("vimeo") || videoUrl.contains("youtube")) {
            webFallback.loadUrl(videoUrl);
        } else {
            String safeUrl = videoUrl.replace("\"", "&quot;");
            String html = "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                    + "<style>html,body{margin:0;height:100%;background:#000;display:flex;align-items:center;justify-content:center;}"
                    + "video{width:100%;max-height:100vh;outline:none;}</style></head><body>"
                    + "<video controls autoplay playsinline src=\"" + safeUrl + "\"></video></body></html>";
            webFallback.loadDataWithBaseURL("https://lms.tmci.uz/", html, "text/html", "UTF-8", null);
        }
    }

    private void sendProgress(int currentSec, int durationSec, int percent, boolean completed) {
        if (resourceId <= 0) return;
        executor.execute(() -> {
            try {
                String endpoint = "https://lms.tmci.uz/student/my-course/calendar/resource/update-progress";
                String body = "_token=" + enc(csrfToken)
                        + "&resource_id=" + resourceId
                        + "&semester_id=" + enc(semesterId)
                        + "&subject_type=" + enc(subjectType)
                        + "&subject_id=" + enc(subjectId)
                        + "&current_time=" + currentSec
                        + "&watched_time=" + currentSec
                        + "&duration=" + durationSec
                        + "&progress=" + percent
                        + "&is_completed=" + (completed ? "1" : "0");

                HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                String cookies = CookieManager.getInstance().getCookie(endpoint);
                if (cookies != null) conn.setRequestProperty("Cookie", cookies);
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("X-Requested-With", "XMLHttpRequest");
                if (!csrfToken.isEmpty()) conn.setRequestProperty("X-CSRF-TOKEN", csrfToken);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
                conn.getResponseCode();
                conn.disconnect();
            } catch (Exception ignored) {}
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(progressTicker);
        if (!switchedToWeb && videoView != null) {
            try {
                lastPositionSec = Math.max(lastPositionSec, videoView.getCurrentPosition() / 1000);
                lastDurationSec = Math.max(lastDurationSec, videoView.getDuration() / 1000);
                int pct = lastDurationSec > 0 ? Math.min(100, (lastPositionSec * 100) / lastDurationSec) : 0;
                if (lastPositionSec > 0 && !sentCompleted) {
                    sendProgress(lastPositionSec, lastDurationSec, pct, pct >= 90);
                }
                if (videoView.isPlaying()) videoView.pause();
            } catch (Exception ignored) {}
        }
        try { if (webFallback != null) webFallback.onPause(); } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(progressTicker);
        try { if (videoView != null) videoView.stopPlayback(); } catch (Exception ignored) {}
        try { if (webFallback != null) webFallback.destroy(); } catch (Exception ignored) {}
        executor.shutdown();
    }

    private String safeStr(String s) { return s == null ? "" : s.trim(); }
    private String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; }
    }
    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}