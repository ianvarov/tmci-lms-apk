package uz.tmci.lms;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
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

    private WebView webView;
    private ProgressBar progressBar;
    private SharedPreferences prefs;
    private ValueCallback<Uri[]> filePathCallback;
    private PermissionRequest pendingPermissionRequest;
    private boolean returnOnDashboard = false;
    private long lastAutoLoginAt = 0;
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

    private boolean isSystemDark() {
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String startUrl = getIntent().getStringExtra(EXTRA_URL);
        if (startUrl == null || startUrl.isEmpty()) {
            startUrl = "https://lms.tmci.uz/student/schedule";
        }
        returnOnDashboard = getIntent().getBooleanExtra(EXTRA_RETURN_ON_DASHBOARD, false);

        boolean dark = isSystemDark();
        int bgColor = dark ? Color.parseColor("#0B0D17") : Color.parseColor("#F1F5F9");

        getWindow().setStatusBarColor(bgColor);
        getWindow().setNavigationBarColor(bgColor);
        if (!dark) {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }

        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(bgColor);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // Minimal native top bar with back to Native Dashboard
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(Color.parseColor("#881337"));
        topBar.setPadding(dp(8), 0, dp(12), 0);

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextColor(Color.WHITE);
        back.setTextSize(22);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        topBar.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView title = new TextView(this);
        title.setText("TMCI LMS");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        topBar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        col.addView(topBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#9F1239")));
        }
        col.addView(progressBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        webView = new WebView(this);
        webView.setVerticalScrollBarEnabled(false);
        col.addView(webView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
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
        cm.setAcceptThirdPartyCookies(webView, true);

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
                progressBar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
                injectCleanCss();
                if (url != null && url.contains("/dashboard") && returnOnDashboard) {
                    setResult(RESULT_OK);
                    finish();
                    return;
                }
                handleLoginPage(url);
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

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String ua, String cd, String mt, long len) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                }
            }
        });

        if (!getIntent().getBooleanExtra("force_web", false) && startUrl != null && startUrl.contains("/student/my-course/calendar/") && !startUrl.contains("/test/") && !startUrl.contains("/resource/")) { Intent ci = new Intent(this, CourseDetailActivity.class); ci.putExtra("url", startUrl); startActivity(ci); finish(); return; }
        webView.loadUrl(startUrl);
    }

    private void injectCleanCss() {
        String css = prefs.getString(KEY_OTA_CSS,
                ".ny-snow,[data-ny-snow],[data-ny-fireworks]{display:none!important;}::-webkit-scrollbar{display:none!important;}");
        String js = "(function(){"
                + "var s=document.getElementById('tmci-clean');"
                + "if(!s){s=document.createElement('style');s.id='tmci-clean';document.head.appendChild(s);}"
                + "s.textContent=" + JSONObject.quote(css) + ";"
                + "var m=[['Bosh sahifa','Asosiy'],['Dars jadvali','Jadval'],['Mening fanlarim','Fanlar'],['Mening baholarim','Baholar']];"
                + "document.querySelectorAll('nav[aria-label=\"Menyu\"] a span, nav[aria-label=\"Menyu\"] button span').forEach(function(el){"
                + "  var t=(el.textContent||'').trim();"
                + "  for(var i=0;i<m.length;i++){if(t===m[i][0]){el.textContent=m[i][1];break;}}"
                + "});"
                + "})();";
        webView.evaluateJavascript(js, null);
    }

    private void handleLoginPage(String url) {
        if (url == null) return;
        String lower = url.toLowerCase();
        if (!lower.contains("login") && !lower.contains("signin")) return;

        String capJs = "(function(){"
                + "if(window.__tmciCap)return;window.__tmciCap=true;"
                + "document.addEventListener('submit',function(){"
                + "  var p=document.querySelector('input[type=\"password\"]');"
                + "  var u=document.querySelector('input[type=\"email\"],input[name*=\"email\" i],input[name*=\"login\" i],input[name*=\"user\" i],input[type=\"text\"]');"
                + "  if(u&&p&&u.value&&p.value&&window.TMCIApp){window.TMCIApp.save(u.value,p.value);}"
                + "},true);"
                + "})();";
        webView.evaluateJavascript(capJs, null);

        if (!prefs.getBoolean(KEY_AUTO, false)) return;
        String user = prefs.getString(KEY_USER, "");
        String pass = prefs.getString(KEY_PASS, "");
        if (user.isEmpty() || pass.isEmpty()) return;

        long now = System.currentTimeMillis();
        if (now - lastAutoLoginAt < 12000) return;
        lastAutoLoginAt = now;

        String js = "(function(){"
                + "var p=document.querySelector('input[type=\"password\"]');"
                + "var u=document.querySelector('input[type=\"email\"],input[name*=\"email\" i],input[name*=\"login\" i],input[name*=\"user\" i],input[type=\"text\"]');"
                + "if(!u||!p)return;"
                + "u.value=" + JSONObject.quote(user) + ";u.dispatchEvent(new Event('input',{bubbles:true}));"
                + "p.value=" + JSONObject.quote(pass) + ";p.dispatchEvent(new Event('input',{bubbles:true}));"
                + "var rem=document.querySelector('input[type=\"checkbox\"]');if(rem&&!rem.checked)rem.click();"
                + "var btn=document.querySelector('button[type=\"submit\"],input[type=\"submit\"]');"
                + "if(btn)setTimeout(function(){btn.click();},150);"
                + "})();";
        webView.evaluateJavascript(js, null);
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