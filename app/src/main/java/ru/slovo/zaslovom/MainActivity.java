package ru.slovazaslovom.game;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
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
    private BannerAdView bannerContainer;
    private TextView bannerDiagnostic;
    private InterstitialAdLoader interstitialLoader;
    private InterstitialAd interstitialAd;
    private RewardedAdLoader rewardedLoader;
    private RewardedAd rewardedAd;
    private boolean adsReady = false;
    private boolean adsInitialized = false;
    private int bannerRetryCount = 0;
    private static final int MAX_BANNER_RETRIES = 2;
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

        bannerDiagnostic = new TextView(this);
        bannerDiagnostic.setText("Проверка баннера: ожидание согласия");
        bannerDiagnostic.setTextColor(android.graphics.Color.rgb(55, 45, 70));
        bannerDiagnostic.setTextSize(12);
        bannerDiagnostic.setPadding(12, 8, 12, 8);
        bannerDiagnostic.setBackgroundColor(android.graphics.Color.rgb(238, 232, 248));
        root.addView(bannerDiagnostic, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        bannerContainer = new BannerAdView(this);
        bannerContainer.setVisibility(View.INVISIBLE);
        root.addView(bannerContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }

    }

    private void updateBannerDiagnostic(String message) {
        runOnUiThread(() -> {
            if (bannerDiagnostic != null) bannerDiagnostic.setText("Баннер: " + message);
        });
    }

    private void initializeYandexAds() {
        if (adsInitialized || isFinishing()) return;
        updateBannerDiagnostic("инициализация рекламного SDK…");
        YandexAds.setUserConsent(true);
        YandexAds.setAppAdAnalyticsReporting(false);
        adsInitialized = true;
        Log.i(TAG, "Starting Yandex Mobile Ads initialization.");
        YandexAds.initialize(this, () -> runOnUiThread(() -> {
            if (isFinishing() || !adsInitialized) return;
            Log.i(TAG, "Yandex Mobile Ads initialized; preparing ad formats.");
            updateBannerDiagnostic("SDK инициализирован, отправляем запрос…");
            interstitialLoader = new InterstitialAdLoader(this);
            rewardedLoader = new RewardedAdLoader(this);
            adsReady = true;
            bannerRetryCount = 0;
            loadBanner();
            loadInterstitial();
            loadRewarded();
        }));
    }

    private void loadBanner() {
        if (!adsReady || isFinishing() || bannerContainer == null) return;
        mainHandler.removeCallbacks(bannerRetryRunnable);
        bannerContainer.setVisibility(View.INVISIBLE);
        bannerContainer.post(() -> {
            if (!adsReady || isFinishing() || bannerContainer == null) return;
            final DisplayMetrics metrics = getResources().getDisplayMetrics();
            int availableWidthPx = bannerContainer.getWidth();
            if (availableWidthPx <= 0) availableWidthPx = metrics.widthPixels;
            final int widthDp = Math.round(availableWidthPx / metrics.density);
            final BannerAdSize adSize = BannerAdSize.sticky(this, widthDp);
            final String bannerId = BANNER_ID;
            Log.i(TAG, "Loading banner. adUnitId=" + bannerId +
                    ", widthDp=" + widthDp + ", viewWidthPx=" + availableWidthPx);
            updateBannerDiagnostic("запрос отправлен; блок " + bannerId + ", ширина " + widthDp + " dp");
            bannerContainer.setAdSize(adSize);
            bannerContainer.setBannerAdEventListener(new BannerAdEventListener() {
                @Override public void onAdLoaded() {
                    runOnUiThread(() -> {
                        if (isFinishing() || bannerContainer == null) {
                            if (bannerContainer != null) bannerContainer.destroy();
                            return;
                        }
                        bannerRetryCount = 0;
                        bannerContainer.setVisibility(View.VISIBLE);
                        bannerContainer.requestLayout();
                        Log.i(TAG, "Banner loaded and visible. measuredWidth=" +
                                bannerContainer.getMeasuredWidth() + ", measuredHeight=" +
                                bannerContainer.getMeasuredHeight());
                        updateBannerDiagnostic("РЕКЛАМА ЗАГРУЖЕНА и отображается");
                    });
                }
                @Override public void onAdFailedToLoad(@NonNull AdRequestError error) {
                    Log.e(TAG, "Banner load failed. code=" + error.getCode() +
                            ", description=" + error.getDescription());
                    updateBannerDiagnostic("ОШИБКА " + error.getCode() + ": " + error.getDescription());
                    runOnUiThread(() -> {
                        if (bannerContainer != null) bannerContainer.setVisibility(View.GONE);
                        if (adsReady && !isFinishing() && bannerRetryCount < MAX_BANNER_RETRIES) {
                            bannerRetryCount++;
                            long delay = bannerRetryCount * 30_000L;
                            mainHandler.removeCallbacks(bannerRetryRunnable);
                            mainHandler.postDelayed(bannerRetryRunnable, delay);
                            Log.i(TAG, "Banner retry " + bannerRetryCount + "/" +
                                    MAX_BANNER_RETRIES + " scheduled after " + delay + " ms.");
                        }
                    });
                }
                @Override public void onAdClicked() { Log.i(TAG, "Banner ad clicked."); }
                @Override public void onImpression(@Nullable ImpressionData data) {
                    Log.i(TAG, "Banner ad impression recorded.");
                    updateBannerDiagnostic("показ подтверждён (impression)");
                }
            });
            bannerContainer.loadAd(new AdRequest.Builder(bannerId).build());
        });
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
                updateBannerDiagnostic("реклама отключена: согласие отозвано");
                adsReady = false;
                mainHandler.removeCallbacks(bannerRetryRunnable);
                adsInitialized = false;
                releaseInterstitial();
                releaseRewarded();
                interstitialLoader = null;
                rewardedLoader = null;
                if (bannerContainer != null) {
                    bannerContainer.setVisibility(View.GONE);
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
