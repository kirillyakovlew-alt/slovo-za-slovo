package ru.slovazaslovom.game;

import android.app.Activity;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.google.android.libraries.ads.mobile.sdk.MobileAds;
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig;
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize;
import com.google.android.libraries.ads.mobile.sdk.banner.AdView;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd;
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback;
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest;
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError;
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration;
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback;
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback;
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader;

import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final String TAG = "SlovoAds";

    // Google AdMob demo IDs. Replace with the app's own IDs before publishing.
    private static final String APP_ID = "ca-app-pub-3940256099942544~3347511713";
    private static final String BANNER_ID = "ca-app-pub-3940256099942544/9214589741";
    private static final String INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712";
    private static final String REWARDED_ID = "ca-app-pub-3940256099942544/5224354917";

    private WebView webView;
    private AdView bannerAdView;
    private FrameLayout bannerContainer;
    private boolean adsInitialized = false;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(android.graphics.Color.rgb(247,243,255));
        getWindow().setNavigationBarColor(android.graphics.Color.rgb(247,245,252));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(android.graphics.Color.rgb(247,245,252));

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
        webView.addJavascriptInterface(new AdsBridge(), "AndroidAds");
        root.addView(webView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        bannerContainer = new FrameLayout(this);
        bannerContainer.setBackgroundColor(android.graphics.Color.rgb(235, 231, 246));
        TextView bannerPlaceholder = new TextView(this);
        bannerPlaceholder.setText("МЕСТО ДЛЯ РЕКЛАМНОГО БАННЕРА");
        bannerPlaceholder.setTextColor(android.graphics.Color.rgb(112, 103, 139));
        bannerPlaceholder.setTextSize(12);
        bannerPlaceholder.setGravity(Gravity.CENTER);
        bannerPlaceholder.setLetterSpacing(0.06f);
        bannerContainer.addView(bannerPlaceholder, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(56), Gravity.CENTER));
        root.addView(bannerContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(56)));
        setContentView(root);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }
        initializeAds();
    }

    private void initializeAds() {
        // GMA Next-Gen initialization must run off the UI thread.
        new Thread(() -> MobileAds.initialize(
                getApplicationContext(),
                new InitializationConfig.Builder(APP_ID).build(),
                status -> runOnUiThread(() -> {
                    adsInitialized = true;
                    loadBanner();
                    startInterstitialPreload();
                    startRewardedPreload();
                }))).start();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void loadBanner() {
        if (isFinishing() || bannerContainer == null) return;
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int widthDp = (int) (metrics.widthPixels / metrics.density);
        AdSize size = AdSize.getLargeAnchoredAdaptiveBannerAdSize(this, widthDp);
        bannerAdView = new AdView(this);
        bannerAdView.loadAd(new BannerAdRequest.Builder(BANNER_ID, size).build(),
                new AdLoadCallback<BannerAd>() {
                    @Override public void onAdLoaded(@NonNull BannerAd ad) {
                        runOnUiThread(() -> {
                            if (bannerContainer != null) {
                                bannerContainer.removeAllViews();
                                bannerContainer.getLayoutParams().height = LinearLayout.LayoutParams.WRAP_CONTENT;
                                bannerContainer.addView(bannerAdView, new FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                                        Gravity.CENTER));
                            }
                        });
                    }
                    @Override public void onAdFailedToLoad(@NonNull LoadAdError error) {
                        Log.w(TAG, "Banner failed: " + error.getMessage());
                        // Keep the visible placeholder when no ad is available.

                    }
                });
    }

    private void startInterstitialPreload() {
        AdRequest request = new AdRequest.Builder(INTERSTITIAL_ID).build();
        InterstitialAdPreloader.start(INTERSTITIAL_ID, new PreloadConfiguration(request));
    }

    private void startRewardedPreload() {
        AdRequest request = new AdRequest.Builder(REWARDED_ID).build();
        RewardedAdPreloader.start(REWARDED_ID, new PreloadConfiguration(request));
    }

    private void callJs(String script) {
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(script, null);
        });
    }

    private class AdsBridge {
        @JavascriptInterface
        public void showInterstitial() {
            runOnUiThread(() -> {
                if (!adsInitialized) {
                    callJs("window.onInterstitialUnavailable && window.onInterstitialUnavailable()");
                    return;
                }
                InterstitialAd ad = InterstitialAdPreloader.pollAd(INTERSTITIAL_ID);
                if (ad == null) {
                    callJs("window.onInterstitialUnavailable && window.onInterstitialUnavailable()");
                    return;
                }
                AtomicBoolean finished = new AtomicBoolean(false);
                Runnable finish = () -> {
                    if (finished.compareAndSet(false, true)) {
                        callJs("window.onInterstitialClosed && window.onInterstitialClosed()");
                    }
                };
                ad.setAdEventCallback(new InterstitialAdEventCallback() {
                    @Override public void onAdDismissedFullScreenContent() { finish.run(); }
                    @Override public void onAdFailedToShowFullScreenContent(
                            @NonNull FullScreenContentError error) {
                        Log.w(TAG, "Interstitial failed to show: " + error.getMessage());
                        if (finished.compareAndSet(false, true)) {
                            callJs("window.onInterstitialUnavailable && window.onInterstitialUnavailable()");
                        }
                    }
                });
                try {
                    ad.show(MainActivity.this);
                } catch (Exception e) {
                    Log.w(TAG, "Interstitial show error", e);
                    finish.run();
                }
            });
        }

        @JavascriptInterface
        public void showRewarded() {
            runOnUiThread(() -> {
                if (!adsInitialized) {
                    callJs("window.onRewardAdResult && window.onRewardAdResult(false)");
                    return;
                }
                RewardedAd ad = RewardedAdPreloader.pollAd(REWARDED_ID);
                if (ad == null) {
                    callJs("window.onRewardAdResult && window.onRewardAdResult(false)");
                    return;
                }
                AtomicBoolean earned = new AtomicBoolean(false);
                AtomicBoolean finished = new AtomicBoolean(false);
                Runnable finish = () -> {
                    if (finished.compareAndSet(false, true)) {
                        callJs("window.onRewardAdResult && window.onRewardAdResult(" + earned.get() + ")");
                    }
                };
                ad.setAdEventCallback(new RewardedAdEventCallback() {
                    @Override public void onAdDismissedFullScreenContent() { finish.run(); }
                    @Override public void onAdFailedToShowFullScreenContent(
                            @NonNull FullScreenContentError error) {
                        Log.w(TAG, "Rewarded ad failed to show: " + error.getMessage());
                        finish.run();
                    }
                });
                try {
                    ad.show(MainActivity.this, rewardItem -> earned.set(true));
                } catch (Exception e) {
                    Log.w(TAG, "Rewarded show error", e);
                    finish.run();
                }
            });
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (webView != null) webView.saveState(state);
    }

    @Override protected void onDestroy() {
        if (bannerAdView != null) bannerAdView.destroy();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}
