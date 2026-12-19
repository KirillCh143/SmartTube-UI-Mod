package com.liskovsoft.smartyoutubetv2.common.app.presenters.settings;

import android.content.Context;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.dpi.DpiStrategy;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.common.proxy.DpiBypassManager;

import java.util.ArrayList;
import java.util.List;

/**
 * MOD: the extras of the modification (a separate section of the settings).
 */
public class ModSettingsPresenter extends BasePresenter<Void> {
    private final PlayerTweaksData mPlayerTweaksData;
    private final DpiBypassManager mDpiBypassManager;

    public ModSettingsPresenter(Context context) {
        super(context);
        mPlayerTweaksData = PlayerTweaksData.instance(context);
        mDpiBypassManager = DpiBypassManager.instance(context);
    }

    public static ModSettingsPresenter instance(Context context) {
        return new ModSettingsPresenter(context);
    }

    public void show() {
        AppDialogPresenter settingsPresenter = AppDialogPresenter.instance(getContext());

        appendDpiBypassCategory(settingsPresenter);
        appendPlaybackCategory(settingsPresenter);

        settingsPresenter.showDialog(getContext().getString(R.string.settings_mod));
    }

    private void appendDpiBypassCategory(AppDialogPresenter settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();
        DpiStrategy manual = mDpiBypassManager.getManualStrategy();
        String[] titles = getContext().getResources().getStringArray(R.array.dpi_bypass_strategies);

        options.add(UiOptionItem.from(getContext().getString(R.string.dpi_bypass_off),
                option -> mDpiBypassManager.setOff(),
                mDpiBypassManager.isOff()));

        String autoTitle = getContext().getString(R.string.dpi_bypass_auto);
        DpiStrategy learned = mDpiBypassManager.getLearnedStrategy();

        if (learned != null) {
            autoTitle += " · " + getContext().getString(R.string.dpi_bypass_auto_learned, learned.getId());
        }

        options.add(UiOptionItem.from(autoTitle,
                option -> {
                    mDpiBypassManager.setAuto();
                    showProxyConflictIfNeeded();
                },
                mDpiBypassManager.isAuto()));

        for (DpiStrategy strategy : DpiStrategy.values()) {
            int index = strategy.getId() - 1;
            String title = getContext().getString(R.string.dpi_bypass_strategy, strategy.getId(),
                    index < titles.length ? titles[index] : strategy.name());

            options.add(UiOptionItem.from(title,
                    option -> {
                        mDpiBypassManager.setManualStrategy(strategy);
                        showProxyConflictIfNeeded();
                    },
                    strategy == manual));
        }

        settingsPresenter.appendRadioCategory(getContext().getString(R.string.dpi_bypass), options);
    }

    private void showProxyConflictIfNeeded() {
        if (mDpiBypassManager.isUserProxyEnabled()) {
            MessageHelpers.showLongMessage(getContext(), R.string.dpi_bypass_proxy_conflict);
        }
    }

    private void appendPlaybackCategory(AppDialogPresenter settingsPresenter) {
        List<OptionItem> options = new ArrayList<>();

        options.add(UiOptionItem.from(getContext().getString(R.string.playback_prefetch),
                option -> mPlayerTweaksData.setPlaybackPrefetchEnabled(option.isSelected()),
                mPlayerTweaksData.isPlaybackPrefetchEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.next_video_prefetch),
                option -> mPlayerTweaksData.setNextVideoPrefetchEnabled(option.isSelected()),
                mPlayerTweaksData.isNextVideoPrefetchEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.fast_start_buffer),
                option -> mPlayerTweaksData.setFastBufferEnabled(option.isSelected()),
                mPlayerTweaksData.isFastBufferEnabled()));

        options.add(UiOptionItem.from(getContext().getString(R.string.keyframe_resume),
                getContext().getString(R.string.keyframe_resume_desc),
                option -> mPlayerTweaksData.setKeyframeResumeEnabled(option.isSelected()),
                mPlayerTweaksData.isKeyframeResumeEnabled()));

        settingsPresenter.appendCheckedCategory(getContext().getString(R.string.mod_playback), options);
    }
}
