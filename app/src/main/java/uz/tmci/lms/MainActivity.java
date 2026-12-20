package uz.tmci.lms;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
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
import android.view.MotionEvent;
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

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;

public class MainActivity extends Activity {

    private static final String URL_DASHBOARD = "https://lms.tmci.uz/dashboard";
    private static final String REMOTE_CSS_URL = "https://raw.githubusercontent.com/ianvarov/tmci-lms-apk/main/remote/theme.css";
    private static final String REMOTE_JS_URL = "https://raw.githubusercontent.com/ianvarov/tmci-lms-apk/main/remote/theme.js";

    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final int CAMERA_PERMISSION_REQUEST = 1002;
    private static final int LOCK_REQUEST = 1003;
    private static final int NOTIF_PERMISSION_REQUEST = 1004;
    private static final long KEEP_ALIVE_MS = 30 * 60 * 1000L;

    private static final String PREFS_NAME = "tmci_lms_prefs";
    private static final String KEY_USER = "login_user";
    private static final String KEY_PASS = "login_pass";
    private static final String KEY_AUTO = "auto_login";
    private static final String KEY_OTA_CSS = "ota_css";
    private static final String KEY_OTA_JS = "ota_js";

    private static final int COLOR_PRIMARY = Color.parseColor("#881337");
    private static final int COLOR_ACCENT = Color.parseColor("#9F1239");

    private WebView webView;
    private ProgressBar progressBar;
    private ProgressBar pullIndicator;
    private LinearLayout errorLayout;
    private LinearLayout reloginOverlay;
    private LinearLayout lockOverlay;
    private FrameLayout splashLayout;

    private SharedPreferences prefs;
    private ValueCallback<Uri[]> filePathCallback;
    private PermissionRequest pendingPermissionRequest;
    private String lastFailedUrl = URL_DASHBOARD;
    private boolean splashDismissed = false;
    private boolean unlockedThisSession = false;
    private long lastAutoLoginAt = 0;

    private float pullStartY = -1f;
    private boolean isPulling = false;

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

    private class AppBridge {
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

        @JavascriptInterface
        public void scheduleClass(String timeStr, String title) {
            if (timeStr == null || title == null) return;
            String[] parts = timeStr.trim().split(":");
            if (parts.length < 2) return;
            try {
                int hour = Integer.parseInt(parts[0]);
                int minute = Integer.parseInt(parts[1]);
                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.HOUR_OF_DAY, hour);
                cal.set(Calendar.MINUTE, minute);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                long triggerAt = cal.getTimeInMillis() - (15 * 60 * 1000L);
                if (triggerAt <= System.currentTimeMillis()) return;

                int reqId = (hour * 60 + minute);
                Intent intent = new Intent(MainActivity.this, ClassReminderReceiver.class);
                intent.putExtra(ClassReminderReceiver.EXTRA_TITLE, title.trim());
                intent.putExtra(ClassReminderReceiver.EXTRA_TIME, timeStr.trim());
                intent.putExtra(ClassReminderReceiver.EXTRA_ID, reqId);

                PendingIntent pi = PendingIntent.getBroadcast(
                        MainActivity.this,
                        reqId,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );

                AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
                if (am != null) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private boolean isSystemDark() {
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIF_PERMISSION_REQUEST);
            }
        }

        FrameLayout outerRoot = new FrameLayout(this);
        outerRoot.setBackgroundColor(bgColor);

        FrameLayout contentFrame = new FrameLayout(this);
        contentFrame.setFitsSystemWindows(true);
        contentFrame.setBackgroundColor(bgColor);

        webView = new WebView(this);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setBackgroundColor(bgColor);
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

        pullIndicator = new ProgressBar(this);
        pullIndicator.setVisibility(View.GONE);
        FrameLayout.LayoutParams pullParams = new FrameLayout.LayoutParams(dp(38), dp(38));
        pullParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pullParams.topMargin = dp(12);
        GradientDrawable pullBg = new GradientDrawable();
        pullBg.setShape(GradientDrawable.OVAL);
        pullBg.setColor(dark ? Color.parseColor("#1E293B") : Color.WHITE);
        pullBg.setStroke(dp(1), dark ? Color.parseColor("#334155") : Color.parseColor("#E2E8F0"));
        pullIndicator.setBackground(pullBg);
        pullIndicator.setPadding(dp(7), dp(7), dp(7), dp(7));
        contentFrame.addView(pullIndicator, pullParams);

        reloginOverlay = buildReloginOverlay(dark, bgColor);
        reloginOverlay.setVisibility(View.GONE);
        contentFrame.addView(reloginOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        errorLayout = buildErrorScreen(dark, bgColor);
        errorLayout.setVisibility(View.GONE);
        contentFrame.addView(errorLayout, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        lockOverlay = buildLockOverlay(dark, bgColor);
        lockOverlay.setVisibility(View.GONE);
        contentFrame.addView(lockOverlay, new FrameLayout.LayoutParams(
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
        setupPullToRefresh();
        fetchRemoteThemeAsync();

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
            unlockedThisSession = true;
            dismissSplash();
        } else {
            webView.loadUrl(URL_DASHBOARD);
            handler.postDelayed(() -> {
                dismissSplash();
                promptBiometricLockIfNeeded();
            }, 1800);
        }

        handler.postDelayed(keepAliveTask, KEEP_ALIVE_MS);
    }

    private void fetchRemoteThemeAsync() {
        new Thread(() -> {
            String css = downloadText(REMOTE_CSS_URL + "?t=" + System.currentTimeMillis());
            String js = downloadText(REMOTE_JS_URL + "?t=" + System.currentTimeMillis());
            SharedPreferences.Editor ed = prefs.edit();
            boolean changed = false;
            if (css != null && css.length() > 20) {
                ed.putString(KEY_OTA_CSS, css);
                changed = true;
            }
            if (js != null && js.length() > 20) {
                ed.putString(KEY_OTA_JS, js);
                changed = true;
            }
            if (changed) {
                ed.apply();
                handler.post(this::injectAppTheme);
            }
        }).start();
    }

    private String downloadText(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setUseCaches(false);
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void injectAppTheme() {
        String css = prefs.getString(KEY_OTA_CSS, "");
        String remoteJs = prefs.getString(KEY_OTA_JS, "");

        if (!css.isEmpty()) {
            String cssInjector = "(function(){"
                    + "var id='tmci-native-theme';"
                    + "var s=document.getElementById(id);"
                    + "if(!s){s=document.createElement('style');s.id=id;document.head.appendChild(s);}"
                    + "s.textContent=" + JSONObject.quote(css) + ";"
                    + "})();";
            webView.evaluateJavascript(cssInjector, null);
        }

        if (!remoteJs.isEmpty()) {
            webView.evaluateJavascript(remoteJs, null);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupPullToRefresh() {
        webView.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    pullStartY = (webView.getScrollY() == 0) ? event.getRawY() : -1f;
                    isPulling = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (pullStartY >= 0f && webView.getScrollY() == 0) {
                        float dy = event.getRawY() - pullStartY;
                        if (dy > dp(45)) {
                            isPulling = true;
                            pullIndicator.setVisibility(View.VISIBLE);
                            pullIndicator.setTranslationY(Math.min(dy - dp(45), dp(70)));
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (isPulling && (event.getRawY() - pullStartY) > dp(115)) {
                        webView.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        pullIndicator.setTranslationY(dp(12));
                        fetchRemoteThemeAsync();
                        webView.reload();
                        handler.postDelayed(() -> pullIndicator.setVisibility(View.GONE), 900);
                    } else {
                        pullIndicator.setVisibility(View.GONE);
                        pullIndicator.setTranslationY(0f);
                    }
                    pullStartY = -1f;
                    isPulling = false;
                    break;
            }
            return false;
        });
    }

    private LinearLayout buildLockOverlay(boolean dark, int bgColor) {
        LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.CENTER);
        overlay.setBackgroundColor(bgColor);
        overlay.setPadding(dp(28), dp(28), dp(28), dp(28));

        TextView icon = new TextView(this);
        icon.setText("🔒");
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        icon.setGravity(Gravity.CENTER);

        TextView title = new TextView(this);
        title.setText("TMCI LMS himoyalangan");
        title.setTextColor(dark ? Color.WHITE : Color.parseColor("#0F172A"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(12), 0, dp(20));

        Button unlockBtn = new Button(this);
        unlockBtn.setText("Ochish");
        unlockBtn.setAllCaps(false);
        unlockBtn.setTextColor(Color.WHITE);
        unlockBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_ACCENT);
        bg.setCornerRadius(dp(14));
        unlockBtn.setBackground(bg);
        unlockBtn.setPadding(dp(36), dp(12), dp(36), dp(12));
        unlockBtn.setOnClickListener(v -> promptBiometricLockIfNeeded());

        overlay.addView(icon);
        overlay.addView(title);
        overlay.addView(unlockBtn);
        return overlay;
    }

    @SuppressWarnings("deprecation")
    private void promptBiometricLockIfNeeded() {
        if (unlockedThisSession) return;
        KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (km == null || !km.isDeviceSecure()) {
            unlockedThisSession = true;
            lockOverlay.setVisibility(View.GONE);
            return;
        }
        Intent lockIntent = km.createConfirmDeviceCredentialIntent("TMCI LMS", "Ilovani ochish uchun tasdiqlang");
        if (lockIntent != null) {
            lockOverlay.setVisibility(View.VISIBLE);
            startActivityForResult(lockIntent, LOCK_REQUEST);
        } else {
            unlockedThisSession = true;
            lockOverlay.setVisibility(View.GONE);
        }
    }

    private LinearLayout buildReloginOverlay(boolean dark, int bgColor) {
        LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.CENTER);
        overlay.setBackgroundColor(bgColor);

        ProgressBar spinner = new ProgressBar(this);
        TextView text = new TextView(this);
        text.setText("Kirilmoqda...");
        text.setTextColor(dark ? Color.WHITE : Color.parseColor("#0F172A"));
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
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(96), dp(96));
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
        sub.setTextColor(Color.parseColor("#FFE4E6"));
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

    private LinearLayout buildErrorScreen(boolean dark, int bgColor) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(bgColor);
        layout.setPadding(dp(28), dp(28), dp(28), dp(28));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(28), dp(32), dp(28), dp(32));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(dark ? Color.parseColor("#14182A") : Color.WHITE);
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), dark ? Color.parseColor("#2A304A") : Color.parseColor("#E2E8F0"));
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
        title.setTextColor(dark ? Color.WHITE : Color.parseColor("#0F172A"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(12), 0, dp(6));

        TextView subtitle = new TextView(this);
        subtitle.setText("Aloqani tekshirib, qayta urinib ko'ring.");
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        subtitle.setTextColor(dark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B"));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 0, 0, dp(22));

        Button retryBtn = new Button(this);
        retryBtn.setText("Qayta urinish");
        retryBtn.setAllCaps(false);
        retryBtn.setTextColor(Color.WHITE);
        retryBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(COLOR_ACCENT);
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

        webView.addJavascriptInterface(new AppBridge(), "TMCIApp");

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
                pullIndicator.setVisibility(View.GONE);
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
                    pullIndicator.setVisibility(View.GONE);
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
        if (requestCode == LOCK_REQUEST) {
            if (resultCode == RESULT_OK) {
                unlockedThisSession = true;
                lockOverlay.setVisibility(View.GONE);
            } else {
                lockOverlay.setVisibility(View.VISIBLE);
            }
            return;
        }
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