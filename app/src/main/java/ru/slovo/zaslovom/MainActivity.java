package ru.slovazaslovom.game;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.yandex.mobile.ads.banner.BannerAdEventListener;
import com.yandex.mobile.ads.banner.BannerAdSize;
import com.yandex.mobile.ads.banner.BannerAdView;
import com.yandex.mobile.ads.common.AdError;
import com.yandex.mobile.ads.common.AdRequest;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.ImpressionData;
import com.yandex.mobile.ads.common.YandexAds;
import com.yandex.mobile.ads.rewarded.Reward;
import com.yandex.mobile.ads.rewarded.RewardedAd;
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoader;
import com.yandex.mobile.ads.interstitial.InterstitialAd;
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener;
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader;

import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final String TAG = "YandexAds";

    // Production Yandex ad unit IDs provided for this application.
    private static final String BANNER_ID = "R-M-20780826-1";
    private static final String INTERSTITIAL_ID = "R-M-20780826-2";
    private static final String REWARDED_ID = "R-M-20780826-3";

    private WebView webView;
    private BannerAdView bannerAdView;
    private FrameLayout bannerContainer;
    private InterstitialAdLoader interstitialLoader;
    private InterstitialAd interstitialAd;
    private RewardedAdLoader rewardedLoader;
    private RewardedAd rewardedAd;
    private boolean adsReady = false;
    private boolean adsInitialized = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable bannerRetryRunnable = () -> {
        if (adsReady && !isFinishing()) loadBanner();
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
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
        bannerContainer.setVisibility(View.GONE);
        root.addView(bannerContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0));
        setContentView(root);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }

    }

    private void initializeYandexAds() {
        if (adsInitialized || isFinishing()) return;
        YandexAds.setUserConsent(true);
        YandexAds.setUserConsent(true);
        YandexAds.setAppAdAnalyticsReporting(false);
        adsInitialized = true;
        if (bannerContainer != null) {
            bannerContainer.setVisibility(View.INVISIBLE);
            ViewGroup.LayoutParams bannerParams = bannerContainer.getLayoutParams();
            bannerParams.height = dp(56);
            bannerContainer.setLayoutParams(bannerParams);
        }
        interstitialLoader = new InterstitialAdLoader(this);
        rewardedLoader = new RewardedAdLoader(this);
        adsReady = true;
        loadBanner();
        loadInterstitial();
        loadRewarded();
        Log.i(TAG, "Yandex Mobile Ads integration initialized; production ad units are active.");
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void loadBanner() {
        if (!adsReady || isFinishing() || bannerContainer == null) return;
        mainHandler.removeCallbacks(bannerRetryRunnable);
        if (bannerAdView != null) {
            bannerAdView.destroy();
            bannerAdView = null;
        }
        final DisplayMetrics metrics = getResources().getDisplayMetrics();
        final int widthDp = Math.round(metrics.widthPixels / metrics.density);
        final BannerAdSize adSize = BannerAdSize.sticky(this, widthDp);

        bannerAdView = new BannerAdView(this);
        bannerAdView.setAdSize(adSize);
        // Attach the native ad view before requesting an ad so the SDK can measure its parent.
        bannerContainer.removeAllViews();
        bannerContainer.addView(bannerAdView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        bannerAdView.setBannerAdEventListener(new BannerAdEventListener() {
            @Override public void onAdLoaded() {
                runOnUiThread(() -> {
                    if (isFinishing() || bannerContainer == null || bannerAdView == null) {
                        if (bannerAdView != null) bannerAdView.destroy();
                        return;
                    }
                    ViewGroup.LayoutParams params = bannerContainer.getLayoutParams();
                    params.height = LinearLayout.LayoutParams.WRAP_CONTENT;
                    bannerContainer.setLayoutParams(params);
                    bannerContainer.setVisibility(View.VISIBLE);
                    bannerContainer.requestLayout();
                    mainHandler.removeCallbacks(bannerRetryRunnable);
                    Log.i(TAG, "Banner ad loaded and attached.");
                });
            }
            @Override public void onAdFailedToLoad(@NonNull AdRequestError error) {
                Log.w(TAG, "Banner load failed: " + error.getDescription());
                runOnUiThread(() -> {
                    if (bannerContainer != null) bannerContainer.setVisibility(View.GONE);
                    if (bannerAdView != null) {
                        bannerAdView.destroy();
                        bannerAdView = null;
                    }
                    if (adsReady && !isFinishing()) {
                        mainHandler.removeCallbacks(bannerRetryRunnable);
                        mainHandler.postDelayed(bannerRetryRunnable, 30_000L);
                        Log.i(TAG, "Banner retry scheduled in 30 seconds.");
                    }
                });
            }
            @Override public void onAdClicked() {
                Log.i(TAG, "Banner ad clicked.");
            }
            @Override public void onImpression(@Nullable ImpressionData impressionData) {
                Log.i(TAG, "Banner ad impression recorded.");
            }
        });
        bannerAdView.loadAd(new AdRequest.Builder(BANNER_ID).build());
    }

    private void loadInterstitial() {
        if (!adsReady || interstitialLoader == null || isFinishing()) return;
        interstitialLoader.loadAd(new AdRequest.Builder(INTERSTITIAL_ID).build(),
                new InterstitialAdLoadListener() {
                    @Override public void onAdLoaded(@NonNull InterstitialAd ad) {
                        interstitialAd = ad;
                        Log.i(TAG, "Interstitial ad loaded.");
                    }
                    @Override public void onAdFailedToLoad(@NonNull AdRequestError error) {
                        interstitialAd = null;
                        Log.w(TAG, "Interstitial load failed: " + error.getDescription());
                    }
                });
    }

    private void loadRewarded() {
        if (!adsReady || rewardedLoader == null || isFinishing()) return;
        rewardedLoader.loadAd(new AdRequest.Builder(REWARDED_ID).build(),
                new RewardedAdLoadListener() {
                    @Override public void onAdLoaded(@NonNull RewardedAd ad) {
                        rewardedAd = ad;
                        Log.i(TAG, "Rewarded ad loaded.");
                    }
                    @Override public void onAdFailedToLoad(@NonNull AdRequestError error) {
                        rewardedAd = null;
                        Log.w(TAG, "Rewarded load failed: " + error.getDescription());
                    }
                });
    }

    private void callJs(String script) {
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(script, null);
        });
    }

    private void releaseInterstitial() {
        if (interstitialAd != null) {
            interstitialAd.setAdEventListener(null);
            interstitialAd = null;
        }
    }

    private void releaseRewarded() {
        if (rewardedAd != null) {
            rewardedAd.setAdEventListener(null);
            rewardedAd = null;
        }
    }

    private class AdsBridge {
        @JavascriptInterface
        public void closeApp() {
            runOnUiThread(() -> finish());
        }

        @JavascriptInterface
        public void initializeAds() {
            runOnUiThread(() -> initializeYandexAds());
        }

        @JavascriptInterface
        public void disableAds() {
            runOnUiThread(() -> {
                YandexAds.setUserConsent(false);
                adsReady = false;
                mainHandler.removeCallbacks(bannerRetryRunnable);
                adsInitialized = false;
                releaseInterstitial();
                releaseRewarded();
                interstitialLoader = null;
                rewardedLoader = null;
                if (bannerAdView != null) {
                    bannerAdView.destroy();
                    bannerAdView = null;
                }
                if (bannerContainer != null) {
                    bannerContainer.removeAllViews();
                    bannerContainer.setVisibility(View.GONE);
                    ViewGroup.LayoutParams params = bannerContainer.getLayoutParams();
                    params.height = 0;
                    bannerContainer.setLayoutParams(params);
                }
                Log.i(TAG, "Advertising disabled following withdrawal or refusal of consent.");
            });
        }

        @JavascriptInterface
        public void showInterstitial() {
            runOnUiThread(() -> {
                if (!adsReady || interstitialAd == null) {
                    callJs("window.onInterstitialUnavailable && window.onInterstitialUnavailable()");
                    return;
                }
                final InterstitialAd ad = interstitialAd;
                interstitialAd = null;
                AtomicBoolean finished = new AtomicBoolean(false);
                Runnable finish = () -> {
                    if (finished.compareAndSet(false, true)) {
                        ad.setAdEventListener(null);
                        callJs("window.onInterstitialClosed && window.onInterstitialClosed()");
                        loadInterstitial();
                    }
                };
                ad.setAdEventListener(new InterstitialAdEventListener() {
                    @Override public void onAdShown() { Log.i(TAG, "Interstitial ad shown."); }
                    @Override public void onAdFailedToShow(@NonNull AdError error) {
                        Log.w(TAG, "Interstitial show failed: " + error.getDescription());
                        if (finished.compareAndSet(false, true)) {
                            ad.setAdEventListener(null);
                            callJs("window.onInterstitialUnavailable && window.onInterstitialUnavailable()");
                            loadInterstitial();
                        }
                    }
                    @Override public void onAdDismissed() { finish.run(); }
                    @Override public void onAdClicked() { }
                    @Override public void onAdImpression(@Nullable ImpressionData data) { Log.i(TAG, "Interstitial ad impression recorded."); }
                });
                try {
                    ad.show(MainActivity.this);
                } catch (Exception e) {
                    Log.w(TAG, "Interstitial show error", e);
                    if (finished.compareAndSet(false, true)) {
                        ad.setAdEventListener(null);
                        callJs("window.onInterstitialUnavailable && window.onInterstitialUnavailable()");
                        loadInterstitial();
                    }
                }
            });
        }

        @JavascriptInterface
        public void showRewarded() {
            runOnUiThread(() -> {
                if (!adsReady || rewardedAd == null) {
                    callJs("window.onRewardAdResult && window.onRewardAdResult(false)");
                    return;
                }
                final RewardedAd ad = rewardedAd;
                rewardedAd = null;
                AtomicBoolean earned = new AtomicBoolean(false);
                AtomicBoolean finished = new AtomicBoolean(false);
                Runnable finish = () -> {
                    if (finished.compareAndSet(false, true)) {
                        ad.setAdEventListener(null);
                        callJs("window.onRewardAdResult && window.onRewardAdResult(" + earned.get() + ")");
                        loadRewarded();
                    }
                };
                ad.setAdEventListener(new RewardedAdEventListener() {
                    @Override public void onAdShown() { Log.i(TAG, "Rewarded ad shown."); }
                    @Override public void onAdFailedToShow(@NonNull AdError error) {
                        Log.w(TAG, "Rewarded show failed: " + error.getDescription());
                        finish.run();
                    }
                    @Override public void onAdDismissed() { finish.run(); }
                    @Override public void onAdClicked() { }
                    @Override public void onAdImpression(@Nullable ImpressionData data) { Log.i(TAG, "Rewarded ad impression recorded."); }
                    @Override public void onRewarded(@NonNull Reward reward) {
                        earned.set(true);
                    }
                });
                try {
                    ad.show(MainActivity.this);
                } catch (Exception e) {
                    Log.w(TAG, "Rewarded show error", e);
                    finish.run();
                }
            });
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (webView != null) webView.saveState(state);
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(bannerRetryRunnable);
        if (bannerAdView != null) {
            bannerAdView.destroy();
            bannerAdView = null;
        }
        releaseInterstitial();
        releaseRewarded();
        interstitialLoader = null;
        rewardedLoader = null;
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}
