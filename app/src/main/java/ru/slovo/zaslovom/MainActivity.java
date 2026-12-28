package ru.slovazaslovom.game;

import android.app.Activity;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

public class MainActivity extends Activity {
    private WebView webView;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(android.graphics.Color.rgb(247,243,255));
        getWindow().setNavigationBarColor(android.graphics.Color.rgb(247,245,252));
        getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        setContentView(webView);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
            return;
        }
        try {
            File gameFile = new File(getFilesDir(), "index.html");
            if (!gameFile.exists()) {
                InputStream asset = getAssets().open("index.html.gz.b64");
                ByteArrayOutputStream encoded = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = asset.read(buffer)) != -1) encoded.write(buffer, 0, count);
                asset.close();
                byte[] compressed = Base64.decode(encoded.toByteArray(), Base64.DEFAULT);
                GZIPInputStream gzip = new GZIPInputStream(new java.io.ByteArrayInputStream(compressed));
                FileOutputStream output = new FileOutputStream(gameFile);
                while ((count = gzip.read(buffer)) != -1) output.write(buffer, 0, count);
                gzip.close();
                output.close();
            }
            webView.loadUrl("file://" + gameFile.getAbsolutePath());
        } catch (Exception e) {
            android.util.Log.e("SlovoZaSlovom", "Cannot load offline game", e);
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (webView != null) webView.saveState(state);
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}
