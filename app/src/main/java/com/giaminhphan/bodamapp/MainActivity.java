package com.giaminhphan.bodamapp;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.ArrayList;

public class MainActivity extends Activity {
    private static final String HOME = "https://giaminhphan493-coder.github.io/bo-dam/";
    private static final int REQ_MIC = 42;      // trang web xin micro
    private static final int REQ_START = 43;    // xin quyền khi mở ứng dụng
    private WebView web;
    private PermissionRequest pending;
    private String lastStatus = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);   // tiếng của máy khác tự phát
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(false);                        // không phóng to, thu nhỏ
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        web.addJavascriptInterface(new Bridge(), "Android");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith(HOME)) {
                    return false;                       // trang của bộ đàm: mở trong ứng dụng
                }
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (hasMic()) {
                            request.grant(request.getResources());
                            startBackground();
                        } else {
                            pending = request;
                            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
                        }
                    }
                });
            }
        });

        web.resumeTimers();                             // bộ hẹn giờ và kết nối vẫn chạy khi thu nhỏ
        web.loadUrl(HOME);

        if (handleStop(getIntent())) {
            return;
        }
        askStartPermissions();
    }

    private boolean hasMic() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void askStartPermissions() {
        ArrayList<String> need = new ArrayList<>();
        if (!hasMic()) {
            need.add(Manifest.permission.RECORD_AUDIO);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (need.isEmpty()) {
            startBackground();
        } else {
            requestPermissions(need.toArray(new String[0]), REQ_START);
        }
    }

    private void startBackground() {
        startForegroundService(new Intent(this, BoDamService.class));
    }

    private boolean handleStop(Intent intent) {
        if (intent != null && intent.getBooleanExtra("stop", false)) {
            stopService(new Intent(this, BoDamService.class));
            finish();
            return true;
        }
        return false;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleStop(intent);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_MIC && pending != null) {
            if (hasMic()) {
                pending.grant(pending.getResources());
                startBackground();
            } else {
                pending.deny();
            }
            pending = null;
        } else if (requestCode == REQ_START && hasMic()) {
            startBackground();
        }
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        } else {
            moveTaskToBack(true);                       // thu nhỏ, không thoát: bộ đàm vẫn chạy
        }
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) {
            stopService(new Intent(this, BoDamService.class));
        }
        web.destroy();
        super.onDestroy();
    }

    // Trang web gọi Android.status("PHÒNG: 123 · 2 máy") để cập nhật thông báo
    public class Bridge {
        @JavascriptInterface
        public void status(final String text) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (text == null || text.equals(lastStatus)) {
                        return;
                    }
                    lastStatus = text;
                    NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                    if (nm != null) {
                        nm.notify(BoDamService.NOTE_ID, BoDamService.build(MainActivity.this, text));
                    }
                }
            });
        }
    }
}
