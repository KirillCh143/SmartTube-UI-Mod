package com.liskovsoft.smartyoutubetv2.common.proxy;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.ProxyInfo;
import android.os.Build;
import android.os.Parcelable;
import android.util.ArrayMap;

import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.BuildConfig;
import com.liskovsoft.smartyoutubetv2.common.dpi.DpiHosts;
import com.liskovsoft.smartyoutubetv2.common.dpi.DpiProxy;
import com.liskovsoft.smartyoutubetv2.common.dpi.DpiStrategy;
import com.liskovsoft.smartyoutubetv2.common.prefs.DpiBypassData;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * MOD: built-in YouTube unblocking.<br/>
 * The local {@link DpiProxy} becomes the proxy of the whole app (system properties, like the web proxy of the app):
 * OkHttp, HttpURLConnection, Glide, Cronet and WebView go through it. The proxy cuts the ClientHello
 * of the YouTube domains only, other connections are just piped.<br/>
 * Chromium (Cronet, WebView) reads the properties when its network stack starts,
 * a later change is sent to it with the proxy change broadcast.<br/>
 * When the bypass is turned off while the app works, the proxy stays as a plain pipe:
 * the clients built with it keep working.
 */
public class DpiBypassManager {
    private static final String TAG = DpiBypassManager.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static DpiBypassManager sInstance;
    private final Context mContext;
    private final DpiBypassData mData;
    private DpiProxy mProxy;

    private DpiBypassManager(Context context) {
        mContext = context.getApplicationContext();
        mData = DpiBypassData.instance(mContext);
    }

    public static DpiBypassManager instance(Context context) {
        if (sInstance == null) {
            sInstance = new DpiBypassManager(context);
        }

        return sInstance;
    }

    /** At the app start, before any network request */
    public void init() {
        if (!isOff()) {
            apply();
        }
    }

    /** The web proxy of the app is used instead of the bypass */
    public boolean isUserProxyEnabled() {
        return GeneralData.instance(mContext).isProxyEnabled();
    }

    public boolean isOff() {
        return mData.getStrategyId() == DpiBypassData.STRATEGY_OFF;
    }

    /** The engine picks the strategy itself */
    public boolean isAuto() {
        return mData.getStrategyId() == DpiBypassData.STRATEGY_AUTO;
    }

    /** @return the manually chosen strategy or null (off or auto) */
    public DpiStrategy getManualStrategy() {
        return DpiStrategy.fromId(mData.getStrategyId());
    }

    /** @return the strategy learned in the auto mode or null */
    public DpiStrategy getLearnedStrategy() {
        return isAuto() ? DpiStrategy.fromId(mData.getLearnedId()) : null;
    }

    public void setOff() {
        mData.setStrategyId(DpiBypassData.STRATEGY_OFF);
        apply();
    }

    public void setAuto() {
        mData.setStrategyId(DpiBypassData.STRATEGY_AUTO);
        apply();
    }

    /** Only this strategy, without the fallbacks */
    public void setManualStrategy(DpiStrategy strategy) {
        mData.setStrategyId(strategy.getId());
        apply();
    }

    public boolean isActive() {
        return mProxy != null && mProxy.isRunning() && mProxy.getStrategy() != null;
    }

    /** For the logs and the settings: connections through the proxy, with the bypass, failed */
    public String getStats() {
        DpiProxy proxy = mProxy;
        return proxy == null ? "" : proxy.getConnections().get() + "/" + proxy.getBypassed().get() + "/" + proxy.getFailed().get();
    }

    private synchronized void apply() {
        boolean auto = isAuto();
        // Auto: the default strategy first, then the learned one replaces it
        DpiStrategy strategy = auto ? DpiStrategy.DEFAULT : getManualStrategy();

        if (strategy != null && isUserProxyEnabled()) {
            log("The web proxy of the app is enabled, the bypass isn't applied");
            return;
        }

        if (strategy == null) {
            if (mProxy != null) {
                // Keep the port alive as a plain pipe: some clients may be built with it
                mProxy.setStrategy(null);
                clearSystemProxy();
                notifyChromium(null, 0);
                log("Bypass is off");
            }
            return;
        }

        try {
            if (mProxy == null) {
                // The connection log is for the debug builds only (a line per connection)
                mProxy = new DpiProxy(strategy, DpiHosts.YOUTUBE, BuildConfig.DEBUG ? this::log : null);
                mProxy.setLearnedListener(learned -> {
                    if (isAuto()) {
                        mData.setLearnedId(learned != null ? learned.getId() : DpiBypassData.STRATEGY_OFF);
                    }
                });
            }

            mProxy.setStrategy(strategy); // resets the learned strategy
            mProxy.setAutoFallback(auto);
            DpiStrategy learned = getLearnedStrategy();
            mProxy.setLearned(learned);
            int port = mProxy.start();
            setSystemProxy(port);
            notifyChromium(DpiProxy.LOCALHOST, port);
            log("Bypass is on: " + (auto ? "auto, learned " + (learned != null ? learned : "none") : strategy) +
                    ", port " + port + ", Android " + Build.VERSION.RELEASE + ", " + Build.MODEL);
        } catch (Exception e) {
            log("Can't start the bypass proxy: " + e);
        }
    }

    private void log(String message) {
        Log.d(TAG, "%s", message);
    }

    private static void setSystemProxy(int port) {
        System.setProperty("http.proxyHost", DpiProxy.LOCALHOST);
        System.setProperty("http.proxyPort", String.valueOf(port));
        System.setProperty("https.proxyHost", DpiProxy.LOCALHOST);
        System.setProperty("https.proxyPort", String.valueOf(port));
        System.clearProperty("socksProxyHost");
        System.clearProperty("socksProxyPort");
    }

    private static void clearSystemProxy() {
        System.clearProperty("http.proxyHost");
        System.clearProperty("http.proxyPort");
        System.clearProperty("https.proxyHost");
        System.clearProperty("https.proxyPort");
    }

    /**
     * The proxy change broadcast is sent to the Chromium receivers (Cronet, WebView) of the app only.
     * Same approach as {@link ProxyManager}, the receivers exist after Chromium is started.
     */
    @SuppressLint("PrivateApi")
    private void notifyChromium(String host, int port) {
        if (Build.VERSION.SDK_INT < 21) {
            return;
        }

        try {
            Field loadedApkField = mContext.getClass().getField("mLoadedApk");
            loadedApkField.setAccessible(true);
            Object loadedApk = loadedApkField.get(mContext);
            Class<?> loadedApkCls = Class.forName("android.app.LoadedApk");
            Field receiversField = loadedApkCls.getDeclaredField("mReceivers");
            receiversField.setAccessible(true);
            ArrayMap<?, ?> receivers = (ArrayMap<?, ?>) receiversField.get(loadedApk);

            if (receivers == null) {
                return;
            }

            for (Object receiverMap : receivers.values()) {
                for (Object receiver : ((ArrayMap<?, ?>) receiverMap).keySet()) {
                    Class<?> clazz = receiver.getClass();

                    if (clazz.getName().contains("ProxyChangeListener")) {
                        Method onReceive = clazz.getDeclaredMethod("onReceive", Context.class, Intent.class);
                        Intent intent = new Intent(android.net.Proxy.PROXY_CHANGE_ACTION);

                        if (host != null) {
                            intent.putExtra("android.intent.extra.PROXY_INFO", (Parcelable) ProxyInfo.buildDirectProxy(host, port));
                        }

                        onReceive.invoke(receiver, mContext, intent);
                        log("Chromium proxy is updated: " + clazz.getName() + (host != null ? " -> " + host + ":" + port : " -> direct"));
                    }
                }
            }
        } catch (Throwable e) {
            log("Can't update the Chromium proxy: " + e);
        }
    }
}
