package uz.tmci.lms;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONObject;

public class MainActivity extends Activity {

    private static final String URL_DASHBOARD = "https://lms.tmci.uz/dashboard";
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int CAMERA_PERMISSION_REQUEST = 1002;
    private static final long KEEP_ALIVE_MS = 30 * 60 * 1000L;

    private static final String PREFS_NAME = "tmci_lms_prefs";
    private static final String KEY_USER = "login_user";
    private static final String KEY_PASS = "login_pass";
    private static final String KEY_AUTO = "auto_login";

    private static final int COLOR_PRIMARY = Color.parseColor("#1E3A8A");
    private static final int COLOR_ACCENT = Color.parseColor("#2563EB");
    private static final int COLOR_BG = Color.parseColor("#F1F5F9");
    private static final int COLOR_TEXT = Color.parseColor("#0F172A");
    private static final int COLOR_MUTED = Color.parseColor("#64748B");
    private static final int COLOR_DIVIDER = Color.parseColor("#E2E8F0");

    private WebView webView;
    private ProgressBar progressBar;
    private LinearLayout errorLayout;
    private LinearLayout reloginOverlay;
    private FrameLayout splashLayout;

    private SharedPreferences prefs;
    private ValueCallback<Uri[]> filePathCallback;
    private PermissionRequest pendingPermissionRequest;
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

        getWindow().setStatusBarColor(COLOR_BG);
        getWindow().setNavigationBarColor(COLOR_BG);
        int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);

        FrameLayout outerRoot = new FrameLayout(this);
        outerRoot.setBackgroundColor(COLOR_BG);

        FrameLayout contentFrame = new FrameLayout(this);
        contentFrame.setFitsSystemWindows(true);
        contentFrame.setBackgroundColor(COLOR_BG);

        webView = new WebView(this);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setBackgroundColor(COLOR_BG);
        contentFrame.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(COLOR_ACCENT));
        }
        FrameLayout.LayoutParams pbParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(3)
        );
        pbParams.gravity = Gravity.TOP;
        contentFrame.addView(progressBar, pbParams);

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

        outerRoot.addView(contentFrame, new FrameLayout.LayoutParams(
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
            handler.postDelayed(this::dismissSplash, 2200);
        }

        handler.postDelayed(keepAliveTask, KEEP_ALIVE_MS);
    }

    private void injectAppTheme() {
        String css = ""
                + "@import url('https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap');"
                + "@keyframes tmciFadeIn{ from{ opacity:0; transform:translateY(6px); } to{ opacity:1; transform:translateY(0); } }"
                + "*{ -webkit-tap-highlight-color:transparent !important; box-sizing:border-box; font-family:'Plus Jakarta Sans',system-ui,-apple-system,sans-serif !important; }"
                + "html,body{ background:#F1F5F9 !important; color:#0F172A !important; -webkit-font-smoothing:antialiased; overscroll-behavior-y:none; padding-bottom:84px !important; }"
                + "main{ animation:tmciFadeIn .22s ease-out !important; }"
                + "::-webkit-scrollbar{ display:none !important; width:0 !important; height:0 !important; }"
                + "h1,h2,h3{ letter-spacing:-0.025em !important; font-weight:700 !important; color:#0F172A !important; }"
                + "button,a,input,select,textarea{ transition:transform .12s cubic-bezier(.2,.8,.2,1), opacity .12s ease, box-shadow .18s ease !important; }"
                + "button:active,a:active{ transform:scale(0.95) !important; opacity:0.88 !important; }"
                + "button,.btn,[type='submit']{ border-radius:14px !important; font-weight:600 !important; }"
                + "input,select,textarea{ border-radius:14px !important; border-color:#E2E8F0 !important; background:#FFFFFF !important; }"
                + "main .bg-white, main .rounded-lg, main .rounded-xl, main .rounded-2xl, .card{"
                + "  border-radius:20px !important;"
                + "  border:1px solid rgba(226,232,240,0.85) !important;"
                + "  box-shadow:0 4px 20px rgba(15,23,42,0.05) !important;"
                + "}"
                + "header, .top-bar{"
                + "  background:rgba(241,245,249,0.86) !important;"
                + "  backdrop-filter:blur(16px) !important;"
                + "  -webkit-backdrop-filter:blur(16px) !important;"
                + "  border-bottom:1px solid rgba(226,232,240,0.6) !important;"
                + "}"
                + ".tmci-floating-dock{"
                + "  left:12px !important; right:12px !important; bottom:10px !important; width:auto !important;"
                + "  border-radius:24px !important;"
                + "  background:rgba(255,255,255,0.92) !important;"
                + "  backdrop-filter:blur(20px) !important;"
                + "  -webkit-backdrop-filter:blur(20px) !important;"
                + "  box-shadow:0 10px 30px rgba(15,23,42,0.12), 0 0 0 1px rgba(226,232,240,0.9) !important;"
                + "  padding:6px 6px !important;"
                + "}"
                + ".tmci-floating-dock a, .tmci-floating-dock button{"
                + "  font-size:11px !important; font-weight:600 !important; white-space:nowrap !important;"
                + "  letter-spacing:-0.01em !important; border-radius:16px !important;"
                + "}";

        String js = "(function(){"
                + "var id='tmci-native-theme';"
                + "var s=document.getElementById(id);"
                + "if(!s){s=document.createElement('style');s.id=id;document.head.appendChild(s);}"
                + "s.textContent=" + JSONObject.quote(css) + ";"

                + "var labelMap=["
                + "  ['Bosh sahifa','Asosiy'],"
                + "  ['Dars jadvali','Jadval'],"
                + "  ['Mening fanlarim','Fanlar'],"
                + "  ['Mening baholarim','Baholar'],"
                + "  ['Baholarim','Baholar'],"
                + "  ['Fanlarim','Fanlar'],"
                + "  ['Davomat','Davomat'],"
                + "  ['Orqaga','Orqaga']"
                + "];"

                + "function polishUI(){"
                + "  document.querySelectorAll('nav, [role=\"navigation\"], .fixed.bottom-0').forEach(function(el){"
                + "    var r=el.getBoundingClientRect();"
                + "    if(r.height>30 && r.height<120 && r.bottom >= window.innerHeight - 40){"
                + "      el.classList.add('tmci-floating-dock');"
                + "    }"
                + "  });"
                + "  var nodes=document.querySelectorAll('a,button,span,p,div');"
                + "  for(var i=0;i<nodes.length;i++){"
                + "    var n=nodes[i];"
                + "    if(n.children.length>0) continue;"
                + "    var t=(n.textContent||'').trim();"
                + "    if(!t) continue;"
                + "    for(var j=0;j<labelMap.length;j++){"
                + "      if(t===labelMap[j][0]){"
                + "        n.textContent=labelMap[j][1];"
                + "        break;"
                + "      }"
                + "    }"
                + "  }"
                + "}"

                + "polishUI();"
                + "if(!window.__tmciObserver){"
                + "  window.__tmciObserver=new MutationObserver(function(){"
                + "    clearTimeout(window.__tmciPolishTimer);"
                + "    window.__tmciPolishTimer=setTimeout(polishUI,120);"
                + "  });"
                + "  if(document.body){"
                + "    window.__tmciObserver.observe(document.body,{childList:true,subtree:true});"
                + "  }"
                + "}"
                + "})();";

        webView.evaluateJavascript(js, null);
    }

    private LinearLayout buildReloginOverlay() {
        LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.CENTER);
        overlay.setBackgroundColor(COLOR_BG);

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
        cardBg.setCornerRadius(dp(20));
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
        btnBg.setCornerRadius(dp(14));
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

    private boolean isLoginUrl(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase();
        return lower.contains("login") || lower.contains("signin") || lower.contains("auth");
    }

    private void injectCredentialCapture() {
        String js = "(function(){"
                + "if(window.__tmciCaptureBound)return;"
                + "window.__tmciCaptureBound=true;"
                + "document.addEventListener('submit',function(){"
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

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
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
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                injectAppTheme();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
                injectAppTheme();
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
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    boolean needsCamera = false;
                    for (String r : request.getResources()) {
                        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) {
                            needsCamera = true;
                            break;
                        }
                    }
                    if (needsCamera && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        pendingPermissionRequest = request;
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST);
                    } else {
                        request.grant(request.getResources());
                    }
                });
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

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == CAMERA_PERMISSION_REQUEST && pendingPermissionRequest != null) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pendingPermissionRequest.grant(pendingPermissionRequest.getResources());
            } else {
                pendingPermissionRequest.deny();
            }
            pendingPermissionRequest = null;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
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