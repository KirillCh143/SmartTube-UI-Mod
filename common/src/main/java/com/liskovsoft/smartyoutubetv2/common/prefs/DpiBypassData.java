package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.annotation.SuppressLint;
import android.content.Context;

import com.liskovsoft.sharedutils.helpers.Helpers;

/**
 * MOD: settings of the built-in YouTube unblocking (DPI bypass).
 */
public class DpiBypassData {
    /** Strategy id when the bypass is off */
    public static final int STRATEGY_OFF = 0;
    /** The engine picks the strategy itself (fallbacks + the learned strategy) */
    public static final int STRATEGY_AUTO = -1;
    private static final String DPI_BYPASS_DATA = "dpi_bypass_data";
    @SuppressLint("StaticFieldLeak")
    private static DpiBypassData sInstance;
    private final AppPrefs mAppPrefs;
    private int mStrategyId;
    private int mLearnedId;

    private DpiBypassData(Context context) {
        mAppPrefs = AppPrefs.instance(context);
        restoreData();
    }

    public static DpiBypassData instance(Context context) {
        if (sInstance == null) {
            sInstance = new DpiBypassData(context.getApplicationContext());
        }

        return sInstance;
    }

    /** {@link #STRATEGY_OFF}, {@link #STRATEGY_AUTO} or the id of DpiStrategy */
    public int getStrategyId() {
        return mStrategyId;
    }

    public void setStrategyId(int strategyId) {
        if (mStrategyId != strategyId) {
            // The learned strategy belongs to the previous choice
            mLearnedId = STRATEGY_OFF;
        }

        mStrategyId = strategyId;
        persistData();
    }

    /** The strategy learned in the auto mode (kept between the app starts), {@link #STRATEGY_OFF} if none */
    public int getLearnedId() {
        return mLearnedId;
    }

    public void setLearnedId(int learnedId) {
        if (mLearnedId == learnedId) {
            return;
        }

        mLearnedId = learnedId;
        persistData();
    }

    private void restoreData() {
        String data = mAppPrefs.getData(DPI_BYPASS_DATA);

        String[] split = Helpers.splitData(data);

        mStrategyId = Helpers.parseInt(split, 0, STRATEGY_OFF);
        mLearnedId = Helpers.parseInt(split, 1, STRATEGY_OFF);
    }

    private void persistData() {
        mAppPrefs.setData(DPI_BYPASS_DATA, Helpers.mergeData(mStrategyId, mLearnedId));
    }
}
