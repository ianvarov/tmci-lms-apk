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
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONObject;

public class PortalActivity extends Activity {

    public static final String EXTRA_URL = "extra_url";
    public static final String EXTRA_RETURN_ON_DASHBOARD = "extra_return_dashboard";
    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int CAMERA_PERMISSION_REQUEST = 1002;

    private static final String PREFS_NAME = "tmci_lms_prefs";
    private static final String KEY_USER = "login_user";
    private static final String KEY_PASS = "login_pass";
    private static final String KEY_AUTO = "auto_login";
    private static final String KEY_OTA_CSS = "ota_css";

    private static final int BG_DARK = Color.parseColor("#09090D");
    private static final int BG_CARD = Color.parseColor("#13131C");
    private static final int BORDER = Color.parseColor("#252536");
    private static final int ACCENT = Color.parseColor("#F43F5E");
    private static final int TEXT = Color.parseColor("#F8FAFC");

    private WebView webView;
    private ProgressBar progressBar;
    private LinearLayout topBar;
    private SharedPreferences prefs;
    private ValueCallback<Uri[]> filePathCallback;
    private PermissionRequest pendingPermissionRequest;
    private boolean returnOnDashboard = false;
    private boolean dashboardReturned = false;
    private boolean autoLoginAttempted = false;
    private boolean autoCheckInTriggered = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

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

        @JavascriptInterface
        public void haptic() {
            runOnUiThread(() -> {
                if (webView != null) {
                    webView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                }
            });
        }
    }

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        String startUrl = getIntent().getStringExtra(EXTRA_URL);
        if (startUrl == null || startUrl.isEmpty()) {
            startUrl = getIntent().getStringExtra("url");
        }
        if (startUrl == null || startUrl.isEmpty()) {
            startUrl = "https://lms.tmci.uz/student/schedule";
        }
        returnOnDashboard = getIntent().getBooleanExtra(EXTRA_RETURN_ON_DASHBOARD, false);

        if (!getIntent().getBooleanExtra("force_web", false)
                && startUrl.contains("/student/my-course/calendar/")
                && !startUrl.contains("/test/")
                && !startUrl.contains("/resource/")) {
            Intent ci = new Intent(this, CourseDetailActivity.class);
            ci.putExtra("url", startUrl);
            startActivity(ci);
            finish();
            return;
        }

        getWindow().setStatusBarColor(BG_DARK);
        getWindow().setNavigationBarColor(BG_DARK);

        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(BG_DARK);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // Obsidian & Crimson top bar
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(BG_CARD);
        topBar.setPadding(dp(12), dp(8), dp(12), dp(8));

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
        topBar.addView(back, new LinearLayout.LayoutParams(dp(38), dp(38)));

        TextView title = new TextView(this);
        title.setText("TMCI LMS");
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(12);
        topBar.addView(title, tLp);

        col.addView(topBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        }
        col.addView(progressBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)));

        webView = new WebView(this);
        webView.setBackgroundColor(BG_DARK);
        webView.setVerticalScrollBarEnabled(false);
        col.addView(webView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);

        webView.addJavascriptInterface(new CredBridge(), "TMCIApp");

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cm.setAcceptThirdPartyCookies(webView, true);
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String url = uri.toString();
                String scheme = uri.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    if (!getIntent().getBooleanExtra("force_web", false)
                            && url.contains("/student/my-course/calendar/")
                            && !url.contains("/test/")
                            && !url.contains("/resource/")) {
                        Intent ci = new Intent(PortalActivity.this, CourseDetailActivity.class);
                        ci.putExtra("url", url);
                        startActivity(ci);
                        finish();
                        return true;
                    }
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
                progressBar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
                injectCleanCss();
        webView.evaluateJavascript(
            "(function(){" +
            "if(document.getElementById('tmci-v76-fix'))return;" +
            "var s=document.createElement('style');" +
            "s.id='tmci-v76-fix';" +
            "s.textContent='" +
            "html,body,main,#sp-main,.sp-main,.sp-content,.sp-wrap,.container,.container-fluid,.sp-container,[class*=\"max-w-\"]{" +
            "background:#09090D!important;border:none!important;border-left:none!important;border-right:none!important;" +
            "box-shadow:none!important;margin-left:0!important;margin-right:0!important;max-width:100%!important;" +
            "width:100%!important;border-radius:0!important;}" +
            "body{padding:12px!important;overflow-x:hidden!important;}" +
            "#faceVerificationSection,#result,#result .sp-card{" +
            "background:#09090D!important;border:none!important;box-shadow:none!important;" +
            "padding-left:0!important;padding-right:0!important;margin-left:0!important;margin-right:0!important;" +
            "width:100%!important;max-width:100%!important;}" +
            ".alert-success,[role=\"alert\"]{" +
            "background:rgba(16,185,129,0.14)!important;border:1px solid rgba(16,185,129,0.35)!important;" +
            "color:#34D399!important;border-radius:16px!important;}" +
            "';" +
            "document.head.appendChild(s);" +
            "if(!window.__tmciCloseTimer){" +
            "window.__tmciCloseTimer=setInterval(function(){" +
            "var t=(document.body&&document.body.innerText)||'';" +
            "if(/check-in successful/i.test(t)){clearInterval(window.__tmciCloseTimer);setTimeout(function(){window.location.href='tmci://checkin-done';},900);}" +
            "},400);}" +
            "})();", null);
                if (getIntent().getBooleanExtra("auto_checkin", false)) {
                    String hidePageJs = "(function(){"
                            + "var st=document.getElementById('tmci-checkin-only');"
                            + "if(!st){st=document.createElement('style');st.id='tmci-checkin-only';document.head.appendChild(st);}"
                            + "st.textContent='#mainContent,aside#sp-sidebar,header:not(#faceVerificationSection header),nav[aria-label=\"Menyu\"],#sp-backdrop{display:none!important;}'+"
                            + "'html,body,main#sp-main{background:#09090D!important;color:#F8FAFC!important;min-height:100vh!important;padding:12px!important;}'+"
                            + "'#faceVerificationSection,#result .sp-card{background:#13131C!important;border:1px solid #252536!important;border-radius:20px!important;color:#F8FAFC!important;}'+"
                            + "'#videoStream{border:2.5px solid #F43F5E!important;border-radius:18px!important;object-fit:cover!important;background:#000!important;}'+"
                            + "'#stopCamera,#closeFaceVerification,#recapture{background:#1C1C28!important;color:#F8FAFC!important;border:1px solid #2A2A3D!important;border-radius:12px!important;}';"
                            + "if(!window.__tmciCheckInObs){window.__tmciCheckInObs=true;"
                            + "var res=document.getElementById('result');"
                            + "if(res){new MutationObserver(function(){if((res.innerText||'').indexOf('Check-in Successful')>=0){setTimeout(function(){if(window.TMCIApp&&window.TMCIApp.haptic)window.TMCIApp.haptic();window.location.href='tmci://checkin-done';},900);}}).observe(res,{childList:true,subtree:true});}}"
                            + "})();";
                    webView.evaluateJavascript(hidePageJs, null);
                }
                if (url != null && (url.toLowerCase().contains("login") || url.toLowerCase().contains("signin"))) {
                    webView.evaluateJavascript("(function(){document.body.style.background='#09090D';document.querySelectorAll('div,section,main,form').forEach(function(el){var bg=getComputedStyle(el).backgroundColor;if(bg==='rgb(255, 255, 255)'||bg==='rgb(248, 250, 252)'||bg==='rgb(241, 245, 249)'){el.style.background='#13131C';el.style.borderColor='#252536';}});document.querySelectorAll('button').forEach(function(b){if((b.innerText||'').indexOf('Stop Camera')>=0){b.style.background='#1C1C28';b.style.color='#F8FAFC';b.style.border='1px solid #2A2A3D';b.style.borderRadius='14px';}});})();", null);
                } else {
                    webView.evaluateJavascript("(function(){document.querySelectorAll('button').forEach(function(b){var t=(b.innerText||'');if(t.indexOf('Stop Camera')>=0||t.indexOf('Close')>=0){b.style.background='#1C1C28';b.style.color='#F8FAFC';b.style.border='1px solid #2A2A3D';b.style.borderRadius='14px';}});})();", null);
                }
                boolean isLoginUrl = url != null && (url.toLowerCase().contains("login") || url.toLowerCase().contains("signin"));
                setFullscreenMode(isLoginUrl);

                if (url != null && url.contains("/dashboard") && !url.contains("/auth/") && returnOnDashboard && !dashboardReturned) {
                    dashboardReturned = true;
                    CookieManager.getInstance().flush();
                    handler.postDelayed(() -> {
                        CookieManager.getInstance().flush();
                        setResult(RESULT_OK);
                        finish();
                    }, 350);
                    return;
                }
                handleLoginPage(url);
                if (getIntent().getBooleanExtra("auto_checkin", false) && !autoCheckInTriggered && url != null && url.contains("/my-course/calendar/")) {
                    autoCheckInTriggered = true;
                    String ciJs = "(function(){var btns=Array.from(document.querySelectorAll('button,a'));for(var i=0;i<btns.length;i++){var t=(btns[i].innerText||'').toLowerCase();if(t.indexOf('check-in')>=0||t.indexOf('check-out')>=0||t.indexOf('davomat')>=0&&btns[i].tagName==='BUTTON'){btns[i].click();break;}}})();";
                    webView.evaluateJavascript(ciJs, null);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                if (newProgress >= 100) progressBar.setVisibility(View.GONE);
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
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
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

        webView.setDownloadListener((url, ua, cd, mt, len) -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
            }
        });

        setFullscreenMode(startUrl.toLowerCase().contains("login") || startUrl.toLowerCase().contains("signin"));
        webView.loadUrl(startUrl);
    }

    private void injectCleanCss() {
        String css = "html,body{background:#09090D!important;color:#F8FAFC!important;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif!important;margin:0!important;} .ny-snow,[data-ny-snow],[data-ny-fireworks],.ny-bokeh{display:none!important;} .grecaptcha-badge{opacity:0.15!important;transform:scale(0.75);transform-origin:bottom right;} ::-webkit-scrollbar{display:none!important;} header,nav[aria-label=\"Menyu\"],aside#sp-sidebar,#sp-backdrop{display:none!important;} main#sp-main{padding:12px!important;margin:0!important;background:#09090D!important;} .bg-white,.bg-surface,.bg-page,.card,.auth-card,.login-card,[class*=\"bg-white\"]{background:#13131C!important;color:#F8FAFC!important;border-color:#252536!important;} [class*=\"shadow\"]{box-shadow:0 10px 30px rgba(0,0,0,0.45)!important;} input[type=\"text\"],input[type=\"email\"],input[type=\"password\"]{background:#1C1C28!important;color:#F8FAFC!important;border:1.5px solid #2A2A3D!important;border-radius:14px!important;padding:13px 14px!important;outline:none!important;box-shadow:none!important;} input[type=\"text\"]:focus,input[type=\"email\"]:focus,input[type=\"password\"]:focus{border-color:#F43F5E!important;outline:none!important;box-shadow:0 0 0 2px rgba(244,63,94,0.22)!important;} .input-group,.form-control{background:#1C1C28!important;border-color:#2A2A3D!important;border-radius:14px!important;color:#F8FAFC!important;} .input-group-text,.input-group button,.btn-outline-secondary,.btn-light,.dropdown-toggle{background:#1C1C28!important;color:#F8FAFC!important;border:1px solid #2A2A3D!important;border-radius:12px!important;} button[type=\"submit\"],input[type=\"submit\"],.btn-primary,.bg-ruby{background:#F43F5E!important;color:#FFFFFF!important;border:none!important;border-radius:14px!important;font-weight:700!important;} a{color:#FB7185!important;} label,p,span,small{color:#CBD5E1!important;} h1,h2,h3,h4{color:#F8FAFC!important;} video{border-radius:18px!important;object-fit:cover!important;border:2px solid #F43F5E!important;background:#000!important;}";
        String js = "(function(){"
                + "var s=document.getElementById('tmci-clean');"
                + "if(!s){s=document.createElement('style');s.id='tmci-clean';document.head.appendChild(s);}"
                + "s.textContent=" + JSONObject.quote(css) + ";"
                + "})();";
        webView.evaluateJavascript(js, null);
    }

    private void handleLoginPage(String url) {
        if (url == null) return;
        String lower = url.toLowerCase();
        if (!lower.contains("login") && !lower.contains("signin")) return;

        // Always attach credential listener for manual logins
        String capJs = "(function(){"
                + "if(window.__tmciCap)return;window.__tmciCap=true;"
                + "document.addEventListener('submit',function(){"
                + "  var p=document.querySelector('input[type=\"password\"]');"
                + "  var u=document.querySelector('input[type=\"email\"],input[name*=\"email\" i],input[name*=\"login\" i],input[name*=\"user\" i],input[type=\"text\"]');"
                + "  if(u&&p&&u.value&&p.value&&window.TMCIApp){window.TMCIApp.save(u.value,p.value);}"
                + "},true);"
                + "})();";
        webView.evaluateJavascript(capJs, null);

        // Only try auto-login ONCE per activity launch (prevents double-submit / loops)
        if (autoLoginAttempted) return;
        if (!prefs.getBoolean(KEY_AUTO, false)) return;
        String user = prefs.getString(KEY_USER, "");
        String pass = prefs.getString(KEY_PASS, "");
        if (user.isEmpty() || pass.isEmpty()) return;

        autoLoginAttempted = true;

        // Fill credentials and wait for reCAPTCHA v3 before submitting
        String js = "(function(){"
                + "if(window.__tmciAutoDone)return;window.__tmciAutoDone=true;"
                + "var p=document.querySelector('input[type=\"password\"]');"
                + "var u=document.querySelector('input[type=\"email\"],input[name*=\"email\" i],input[name*=\"login\" i],input[name*=\"user\" i],input[type=\"text\"]');"
                + "if(!u||!p)return;"
                + "u.value=" + JSONObject.quote(user) + ";u.dispatchEvent(new Event('input',{bubbles:true}));u.dispatchEvent(new Event('change',{bubbles:true}));"
                + "p.value=" + JSONObject.quote(pass) + ";p.dispatchEvent(new Event('input',{bubbles:true}));p.dispatchEvent(new Event('change',{bubbles:true}));"
                + "var rem=document.querySelector('input[type=\"checkbox\"]');if(rem&&!rem.checked)rem.click();"
                + "var tries=0;"
                + "var submitWhenReady=function(){"
                + "  var btn=document.querySelector('button[type=\"submit\"],input[type=\"submit\"]');"
                + "  if(!btn)return;"
                + "  if(window.grecaptcha&&window.grecaptcha.ready){"
                + "    window.grecaptcha.ready(function(){btn.click();});"
                + "  }else if(tries<8){"
                + "    tries++;setTimeout(submitWhenReady,250);"
                + "  }else{"
                + "    btn.click();"
                + "  }"
                + "};"
                + "setTimeout(submitWhenReady,400);"
                + "})();";
        webView.evaluateJavascript(js, null);
    }

    private void setFullscreenMode(boolean enable) {
        if (topBar != null) {
            topBar.setVisibility(enable ? View.GONE : View.VISIBLE);
        }
        View decor = getWindow().getDecorView();
        if (enable) {
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        } else {
            decor.setSystemUiVisibility(0);
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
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
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            filePathCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
            filePathCallback = null;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}