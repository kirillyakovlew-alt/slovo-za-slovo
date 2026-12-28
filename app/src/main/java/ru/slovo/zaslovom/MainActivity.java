package ru.slovazaslovom.game;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
public class MainActivity extends Activity {
 private WebView webView;
 @Override public void onCreate(Bundle savedInstanceState) {
  super.onCreate(savedInstanceState);
  getWindow().setStatusBarColor(android.graphics.Color.rgb(247,243,255));
  getWindow().setNavigationBarColor(android.graphics.Color.rgb(247,245,252));
  getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
  webView=new WebView(this); WebSettings s=webView.getSettings();
  s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(true); s.setAllowContentAccess(true); s.setSupportZoom(false); s.setBuiltInZoomControls(false);
  webView.setWebViewClient(new WebViewClient()); webView.setWebChromeClient(new WebChromeClient()); setContentView(webView);
  if(savedInstanceState==null) webView.loadUrl("file:///android_asset/index.html"); else webView.restoreState(savedInstanceState);
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(webView!=null)webView.saveState(b);}
 @Override public void onBackPressed(){if(webView!=null&&webView.canGoBack())webView.goBack();else super.onBackPressed();}
}
