package uz.tmci.lms;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

public class MainActivity extends Activity {

    private static final String URL_DASHBOARD = "https://lms.tmci.uz/dashboard";
    private static final String URL_GRADES = "https://lms.tmci.uz/student/grades";
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final long KEEP_ALIVE_MS = 30 * 60 * 1000L; // 30 daqiqa

    private static final String PREFS_NAME = "tmci_lms_prefs";
    private static final String KEY_USER = "login_user";
    private static final String KEY_PASS = "login_pass";
    private static final String KEY_AUTO = "auto_login";

    private static final int COLOR_PRIMARY = Color.parseColor("#1E3A8A");
    private static final int COLOR_ACCENT = Color.parseColor("#3B82F6");
    private static final int COLOR_BG = Color.parseColor("#F8FAFC");
    private static final int COLOR_TEXT = Color.parseColor("#0F172A");
    private static final int COLOR_MUTED = Color.parseColor("#64748B");
    private static final int COLOR_DIVIDER = Color.parseColor("#E2E8F0");

    private WebView webView;
    private ProgressBar progressBar;
    private LinearLayout errorLayout;
    private LinearLayout reloginOverlay;
    private FrameLayout splashLayout;
    private TextView headerTitle;
    private TextView backBtn;
    private TextView navHome;
    private TextView navGrades;
    private TextView navReload;

    private SharedPreferences prefs;
    private ValueCallback<Uri[]> filePathCallback;
    private String lastFailedUrl = URL_DASHBOARD;
    private boolean splashDismissed = false;
    private long lastAutoLoginAt = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable keepAliveTask = new Runnable() {
        @Override
        public void run() {
            if (webView != null) {
                webView.evaluateJavascript(
                        "(function(){try{fetch('/dashboard',{credentials:'same-origin',cache:'no-store'});}catch(e){}})();",
                        null
                );
            }
            handler.postDelayed(this, KEEP_ALIVE_MS);
        }
    };

    private class CredBridge {
        @JavascriptInterface
        public void save(String user, String pass) {
            if (user == null || pass == null) return;
            String u = user.trim();
            if (u.isEmpty() || pass.isEmpty()) return;
            prefs.edit()
                    .putString(KEY_USER, u)
                    .putString(KEY_PASS, pass)
                    .putBoolean(KEY_AUTO, true)
                    .apply();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        getWindow().setStatusBarColor(COLOR_PRIMARY);
        getWindow().setNavigationBarColor(Color.WHITE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            View decor = getWindow().getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        FrameLayout outerRoot = new FrameLayout(this);
        outerRoot.setBackgroundColor(COLOR_PRIMARY);

        LinearLayout mainContainer = new LinearLayout(this);
        mainContainer.setOrientation(LinearLayout.VERTICAL);
        mainContainer.setFitsSystemWindows(true);
        mainContainer.setBackgroundColor(Color.WHITE);

        mainContainer.addView(buildTopBar(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
        ));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(COLOR_ACCENT));
        }
        mainContainer.addView(progressBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(3)
        ));

        FrameLayout contentFrame = new FrameLayout(this);
        webView = new WebView(this);
        contentFrame.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        reloginOverlay = buildReloginOverlay();
        reloginOverlay.setVisibility(View.GONE);
        contentFrame.addView(reloginOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        errorLayout = buildErrorScreen();
        errorLayout.setVisibility(View.GONE);
        contentFrame.addView(errorLayout, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        mainContainer.addView(contentFrame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
        ));

        View divider = new View(this);
        divider.setBackgroundColor(COLOR_DIVIDER);
        mainContainer.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
        ));

        mainContainer.addView(buildBottomBar(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(58)
        ));

        outerRoot.addView(mainContainer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        splashLayout = buildSplashScreen();
        outerRoot.addView(splashLayout, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(outerRoot);

        configureWebView();

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
            dismissSplash();
        } else {
            webView.loadUrl(URL_DASHBOARD);
            handler.postDelayed(this::dismissSplash, 2500);
        }

        handler.postDelayed(keepAliveTask, KEEP_ALIVE_MS);
    }

    private LinearLayout buildReloginOverlay() {
        LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.CENTER);
        overlay.setBackgroundColor(Color.WHITE);

        ProgressBar spinner = new ProgressBar(this);
        TextView text = new TextView(this);
        text.setText("Kirilmoqda...");
        text.setTextColor(COLOR_TEXT);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setPadding(0, dp(14), 0, 0);

        overlay.addView(spinner);
        overlay.addView(text);
        return overlay;
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(COLOR_PRIMARY);
        bar.setPadding(dp(8), 0, dp(8), 0);

        backBtn = new TextView(this);
        backBtn.setText("←");
        backBtn.setTextColor(Color.WHITE);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setVisibility(View.INVISIBLE);
        backBtn.setOnClickListener(v -> {
            if (webView.canGoBack()) {
                webView.goBack();
            }
        });
        bar.addView(backBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        headerTitle = new TextView(this);
        headerTitle.setText("TMCI LMS");
        headerTitle.setTextColor(Color.WHITE);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        headerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        headerTitle.setGravity(Gravity.CENTER);
        bar.addView(headerTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView settingsBtn = new TextView(this);
        settingsBtn.setText("⚙");
        settingsBtn.setTextColor(Color.WHITE);
        settingsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        settingsBtn.setGravity(Gravity.CENTER);
        settingsBtn.setOnClickListener(v -> showAutoLoginDialog());
        bar.addView(settingsBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        return bar;
    }

    private void showAutoLoginDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(4));

        EditText userInput = new EditText(this);
        userInput.setHint("Login yoki email");
        userInput.setText(prefs.getString(KEY_USER, ""));
        userInput.setSingleLine(true);

        EditText passInput = new EditText(this);
        passInput.setHint("Parol");
        passInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passInput.setText(prefs.getString(KEY_PASS, ""));
        passInput.setSingleLine(true);

        CheckBox autoCheck = new CheckBox(this);
        autoCheck.setText("Doimiy kirish (avto-kirish)");
        autoCheck.setChecked(prefs.getBoolean(KEY_AUTO, true));
        autoCheck.setPadding(0, dp(8), 0, 0);

        form.addView(userInput);
        form.addView(passInput);
        form.addView(autoCheck);

        new AlertDialog.Builder(this)
                .setTitle("Sessiya sozlamalari")
                .setMessage("Bir marta kirganingizdan keyin ilova sessiyani avtomatik yangilab turadi.")
                .setView(form)
                .setPositiveButton("Saqlash", (d, w) -> {
                    String u = userInput.getText().toString().trim();
                    String p = passInput.getText().toString();
                    boolean enabled = autoCheck.isChecked() && !u.isEmpty() && !p.isEmpty();
                    prefs.edit()
                            .putString(KEY_USER, u)
                            .putString(KEY_PASS, p)
                            .putBoolean(KEY_AUTO, enabled)
                            .apply();
                    Toast.makeText(this, enabled ? "Saqlandi" : "Yangilandi", Toast.LENGTH_SHORT).show();
                    if (enabled) {
                        lastAutoLoginAt = 0;
                        handleLoginPage(webView.getUrl());
                    }
                })
                .setNeutralButton("Tozalash", (d, w) -> {
                    prefs.edit().clear().apply();
                    Toast.makeText(this, "Saqlangan ma'lumotlar o'chirildi", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Bekor", null)
                .show();
    }

    private boolean isLoginUrl(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase();
        return lower.contains("login") || lower.contains("signin") || lower.contains("auth");
    }

    private void injectCredentialCapture() {
        String js = "(function(){"
                + "if(window.__tmciCaptureBound)return;"
                + "window.__tmciCaptureBound=true;"
                + "document.addEventListener('submit',function(e){"
                + "  var p=document.querySelector('input[type=\"password\"]');"
                + "  var u=document.querySelector('input[type=\"email\"],input[name*=\"email\" i],input[name*=\"login\" i],input[name*=\"user\" i],input[type=\"text\"]');"
                + "  if(u && p && u.value && p.value && window.TMCIApp){"
                + "    window.TMCIApp.save(u.value, p.value);"
                + "  }"
                + "},true);"
                + "})();";
        webView.evaluateJavascript(js, null);
    }

    private void handleLoginPage(String url) {
        if (!isLoginUrl(url)) {
            reloginOverlay.setVisibility(View.GONE);
            return;
        }

        injectCredentialCapture();

        if (!prefs.getBoolean(KEY_AUTO, false)) {
            reloginOverlay.setVisibility(View.GONE);
            return;
        }

        String user = prefs.getString(KEY_USER, "");
        String pass = prefs.getString(KEY_PASS, "");
        if (user.isEmpty() || pass.isEmpty()) {
            reloginOverlay.setVisibility(View.GONE);
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastAutoLoginAt < 12000) {
            reloginOverlay.setVisibility(View.GONE);
            return;
        }

        lastAutoLoginAt = now;
        reloginOverlay.setVisibility(View.VISIBLE);

        // Fail-safe: agar sahifa 6 soniyada o'tmasa overlay'ni yopamiz
        handler.postDelayed(() -> {
            if (isLoginUrl(webView.getUrl())) {
                reloginOverlay.setVisibility(View.GONE);
            }
        }, 6000);

        String jsUser = JSONObject.quote(user);
        String jsPass = JSONObject.quote(pass);

        String js = "(function(){"
                + "var p=document.querySelector('input[type=\"password\"]');"
                + "var u=document.querySelector('input[type=\"email\"],input[name*=\"email\" i],input[name*=\"login\" i],input[name*=\"user\" i],input[type=\"text\"]');"
                + "if(!u || !p)return;"
                + "function setVal(el,val){"
                + "  el.focus();"
                + "  el.value=val;"
                + "  el.dispatchEvent(new Event('input',{bubbles:true}));"
                + "  el.dispatchEvent(new Event('change',{bubbles:true}));"
                + "}"
                + "setVal(u," + jsUser + ");"
                + "setVal(p," + jsPass + ");"
                + "var rem=document.querySelector('input[type=\"checkbox\"]');"
                + "if(rem && !rem.checked){rem.click();}"
                + "var btn=document.querySelector('button[type=\"submit\"],input[type=\"submit\"]');"
                + "if(btn){setTimeout(function(){btn.click();},150);}"
                + "else if(p.form){setTimeout(function(){p.form.submit();},150);}"
                + "})();";

        webView.evaluateJavascript(js, null);
    }

    private LinearLayout buildBottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.WHITE);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        navHome = createNavItem("⌂\nBosh sahifa", true, () -> {
            setActiveTab(true);
            headerTitle.setText("Bosh sahifa");
            errorLayout.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            webView.loadUrl(URL_DASHBOARD);
        });

        navGrades = createNavItem("★\nBaholar", false, () -> {
            setActiveTab(false);
            headerTitle.setText("Baholar");
            errorLayout.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            webView.loadUrl(URL_GRADES);
        });

        navReload = createNavItem("↻\nYangilash", false, () -> {
            errorLayout.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            webView.reload();
        });

        bar.addView(navHome, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        bar.addView(navGrades, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        bar.addView(navReload, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        return bar;
    }

    private TextView createNavItem(String label, boolean active, Runnable onClick) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setLineSpacing(dp(2), 1f);
        tv.setTextColor(active ? COLOR_PRIMARY : COLOR_MUTED);
        tv.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setOnClickListener(v -> onClick.run());
        return tv;
    }

    private void setActiveTab(boolean isHome) {
        navHome.setTextColor(isHome ? COLOR_PRIMARY : COLOR_MUTED);
        navHome.setTypeface(isHome ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        navGrades.setTextColor(!isHome ? COLOR_PRIMARY : COLOR_MUTED);
        navGrades.setTypeface(!isHome ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private FrameLayout buildSplashScreen() {
        FrameLayout splash = new FrameLayout(this);
        splash.setBackgroundColor(COLOR_PRIMARY);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_launcher);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(92), dp(92));
        iconParams.bottomMargin = dp(16);
        center.addView(icon, iconParams);

        TextView title = new TextView(this);
        title.setText("TMCI LMS");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        center.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Talabalar portali");
        sub.setTextColor(Color.parseColor("#CBD5E1"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, 0);
        center.addView(sub);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        lp.gravity = Gravity.CENTER;
        splash.addView(center, lp);
        return splash;
    }

    private void dismissSplash() {
        if (splashDismissed) return;
        splashDismissed = true;
        splashLayout.animate()
                .alpha(0f)
                .setDuration(250)
                .withEndAction(() -> splashLayout.setVisibility(View.GONE))
                .start();
    }

    private LinearLayout buildErrorScreen() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(COLOR_BG);
        layout.setPadding(dp(28), dp(28), dp(28), dp(28));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(28), dp(32), dp(28), dp(32));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(dp(18));
        cardBg.setStroke(dp(1), COLOR_DIVIDER);
        card.setBackground(cardBg);

        TextView emoji = new TextView(this);
        emoji.setText("⚠");
        emoji.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        emoji.setTextColor(Color.parseColor("#F59E0B"));
        emoji.setGravity(Gravity.CENTER);

        TextView title = new TextView(this);
        title.setText("Internet aloqasi yo'q");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(COLOR_TEXT);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(12), 0, dp(6));

        TextView subtitle = new TextView(this);
        subtitle.setText("Aloqani tekshirib, qayta urinib ko'ring.");
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        subtitle.setTextColor(COLOR_MUTED);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 0, 0, dp(22));

        Button retryBtn = new Button(this);
        retryBtn.setText("Qayta urinish");
        retryBtn.setAllCaps(false);
        retryBtn.setTextColor(Color.WHITE);
        retryBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(COLOR_PRIMARY);
        btnBg.setCornerRadius(dp(12));
        retryBtn.setBackground(btnBg);
        retryBtn.setPadding(dp(28), dp(12), dp(28), dp(12));
        retryBtn.setOnClickListener(v -> {
            errorLayout.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            webView.loadUrl(lastFailedUrl);
        });

        card.addView(emoji);
        card.addView(title);
        card.addView(subtitle);
        card.addView(retryBtn);

        layout.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        return layout;
    }

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(true);

        webView.addJavascriptInterface(new CredBridge(), "TMCIApp");

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                errorLayout.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
                progressBar.setVisibility(View.VISIBLE);
                updateNavigationState(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
                updateNavigationState(url);
                dismissSplash();
                handleLoginPage(url);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    lastFailedUrl = request.getUrl().toString();
                    progressBar.setVisibility(View.GONE);
                    reloginOverlay.setVisibility(View.GONE);
                    webView.setVisibility(View.GONE);
                    errorLayout.setVisibility(View.VISIBLE);
                    dismissSplash();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                if (newProgress >= 100) {
                    progressBar.setVisibility(View.GONE);
                }
            }

            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                } catch (Exception ignored) {
                }
            }
        });
    }

    private void updateNavigationState(String url) {
        backBtn.setVisibility(webView.canGoBack() ? View.VISIBLE : View.INVISIBLE);
        if (url != null) {
            if (url.contains("/grades")) {
                headerTitle.setText("Baholar");
                setActiveTab(false);
            } else if (url.contains("/dashboard")) {
                headerTitle.setText("Bosh sahifa");
                setActiveTab(true);
            } else if (isLoginUrl(url)) {
                headerTitle.setText("Kirish");
            } else {
                headerTitle.setText("TMCI LMS");
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(keepAliveTask);
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}