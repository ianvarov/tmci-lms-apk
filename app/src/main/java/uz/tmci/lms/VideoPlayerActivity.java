package uz.tmci.lms;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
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

import java.util.HashMap;
import java.util.Map;

public class VideoPlayerActivity extends Activity {

    private static final int BG_DARK = Color.parseColor("#09090D");
    private static final int BG_CARD = Color.parseColor("#13131C");
    private static final int BORDER = Color.parseColor("#252536");
    private static final int TEXT = Color.parseColor("#F8FAFC");
    private static final int TEXT_DIM = Color.parseColor("#94A3B8");

    private VideoView videoView;
    private WebView webFallback;
    private ProgressBar loader;
    private String videoUrl = "";
    private String title = "Video dars";
    private boolean switchedToWeb = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(BG_DARK);
        getWindow().setNavigationBarColor(BG_DARK);

        videoUrl = getIntent().getStringExtra("url");
        String t = getIntent().getStringExtra("title");
        if (t != null && !t.trim().isEmpty()) title = t.trim();

        if (videoUrl == null || videoUrl.isEmpty()) {
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);

        // Top Bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(14), dp(12), dp(14), dp(12));
        top.setBackgroundColor(BG_CARD);

        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_chevron);
        back.setRotation(180f);
        back.setColorFilter(TEXT);
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(BG_DARK);
        btnBg.setCornerRadius(dp(12));
        btnBg.setStroke(dp(1), BORDER);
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

        // Player area
        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);

        videoView = new VideoView(this);
        FrameLayout.LayoutParams vLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        stage.addView(videoView, vLp);

        loader = new ProgressBar(this);
        FrameLayout.LayoutParams lLp = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER);
        stage.addView(loader, lLp);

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
    }

    private void playNative() {
        MediaController mc = new MediaController(this);
        mc.setAnchorView(videoView);
        videoView.setMediaController(mc);

        videoView.setOnPreparedListener(mp -> {
            loader.setVisibility(View.GONE);
            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
            videoView.start();
        });

        videoView.setOnErrorListener((mp, what, extra) -> {
            if (!switchedToWeb) {
                playInWebView();
            } else {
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
            if (cookies != null && !cookies.isEmpty()) {
                headers.put("Cookie", cookies);
            }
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

    @Override
    protected void onPause() {
        super.onPause();
        try {
            if (videoView != null && videoView.isPlaying()) videoView.pause();
            if (webFallback != null) webFallback.onPause();
        } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (videoView != null) videoView.stopPlayback();
            if (webFallback != null) webFallback.destroy();
        } catch (Exception ignored) {}
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}