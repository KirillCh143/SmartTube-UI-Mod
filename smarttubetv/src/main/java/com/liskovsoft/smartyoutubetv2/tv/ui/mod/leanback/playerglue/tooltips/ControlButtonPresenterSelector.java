/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the License
 * is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express
 * or implied. See the License for the specific language governing permissions and limitations under
 * the License.
 */
package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.widget.ImageViewCompat;
import androidx.leanback.widget.Action;
import androidx.leanback.widget.PlaybackControlsRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.PresenterSelector;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.ChannelAction;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.CountAction;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.PaddingAction;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.TwoStateAction;

/**
 * Displays the controls of a {@link PlaybackControlsRow}: round icon buttons, text pills (description, subscribe)
 * and the channel avatar. Binds to items of type {@link Action}.
 */
public class ControlButtonPresenterSelector extends PresenterSelector {
    private final ControlButtonPresenter mPillPresenter;
    private final ControlButtonPresenter mStandalonePresenter;
    private final Presenter[] mPresenters;

    public ControlButtonPresenterSelector(boolean tooltipsEnabled) {
        mPillPresenter = new ControlButtonPresenter(false, tooltipsEnabled);
        mStandalonePresenter = new ControlButtonPresenter(true, tooltipsEnabled);
        mPresenters = new Presenter[]{mStandalonePresenter};
    }

    /**
     * Buttons that sit on the common background of their group.
     */
    public ControlButtonPresenter getPillPresenter() {
        return mPillPresenter;
    }

    /**
     * Buttons that have their own background.
     */
    public ControlButtonPresenter getStandalonePresenter() {
        return mStandalonePresenter;
    }

    public Presenter getPrimaryPresenter() {
        return mStandalonePresenter;
    }

    public Presenter getSecondaryPresenter() {
        return mStandalonePresenter;
    }

    @Override
    public Presenter getPresenter(Object item) {
        return mStandalonePresenter;
    }

    @Override
    public Presenter[] getPresenters() {
        return mPresenters;
    }

    static class ActionViewHolder extends Presenter.ViewHolder {
        final ImageView mIcon;
        final TextView mLabel;
        final TextView mCount;
        final View mFocusableView;
        Action mAction;
        boolean mTooltipsEnabled;

        public ActionViewHolder(View view) {
            super(view);
            mIcon = (ImageView) view.findViewById(R.id.icon);
            mLabel = (TextView) view.findViewById(R.id.label);
            mCount = (TextView) view.findViewById(R.id.count);
            mFocusableView = view; // the root view is the button itself
        }
    }

    public static class ControlButtonPresenter extends Presenter {
        private final boolean mStandalone;
        private final boolean tooltipsEnabled;

        ControlButtonPresenter(boolean standalone, boolean tooltipsEnabled) {
            mStandalone = standalone;
            this.tooltipsEnabled = tooltipsEnabled;
        }

        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.player_control_button, parent, false);
            ActionViewHolder vh = new ActionViewHolder(v);
            vh.mTooltipsEnabled = tooltipsEnabled;

            if (mStandalone) {
                vh.mFocusableView.setBackgroundResource(R.drawable.player_button_bg_standalone);
            }

            vh.mFocusableView.setOnFocusChangeListener((view, hasFocus) -> applyFocusState(vh, hasFocus));

            return vh;
        }

        // Used inside: com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.ControlBarPresenter.ViewHolder.bindControlToAction()
        // Restore focus: com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.ControlBar.onRequestFocusInDescendants()
        @Override
        public void onBindViewHolder(ViewHolder viewHolder, Object item) {
            Action action = (Action) item;
            ActionViewHolder vh = (ActionViewHolder) viewHolder;
            Context context = vh.view.getContext();
            vh.mAction = action;

            boolean isText = isTextAction(action);
            boolean isCenter = action instanceof PlaybackControlsRow.PlayPauseAction;
            boolean isAvatar = action instanceof ChannelAction && ((ChannelAction) action).isAvatar();

            int size = context.getResources().getDimensionPixelSize(
                    isCenter ? R.dimen.player_button_size_center : R.dimen.player_button_size);
            vh.view.setMinimumWidth(size);
            vh.view.setMinimumHeight(size);

            // Icon / text
            if (isText) {
                vh.mIcon.setVisibility(View.GONE);
                vh.mIcon.setImageDrawable(null);
                vh.mLabel.setVisibility(View.VISIBLE);
                vh.mLabel.setText(getText(context, action));
            } else {
                vh.mLabel.setVisibility(View.GONE);
                vh.mIcon.setVisibility(View.VISIBLE);
                vh.mIcon.setImageDrawable(action.getIcon());

                int iconSize = isAvatar ? size : context.getResources().getDimensionPixelSize(
                        isCenter ? R.dimen.player_button_icon_center : R.dimen.player_button_icon);
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) vh.mIcon.getLayoutParams();
                lp.width = iconSize;
                lp.height = iconSize;
                vh.mIcon.setLayoutParams(lp);

                int padding = 0;
                if (action instanceof PaddingAction) {
                    padding = ((PaddingAction) action).getPadding();
                }
                vh.mIcon.setPadding(padding, padding, padding, padding);
            }

            // Counter (likes / dislikes) or the tooltip under the button
            updateCount(vh);

            applyFocusState(vh, vh.mFocusableView.hasFocus());

            CharSequence contentDescription = TextUtils.isEmpty(action.getLabel2())
                    ? action.getLabel1() : action.getLabel2();
            if (!TextUtils.equals(vh.mFocusableView.getContentDescription(), contentDescription)) {
                vh.mFocusableView.setContentDescription(contentDescription);
                vh.mFocusableView.sendAccessibilityEvent(
                        AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
            }
        }

        private static boolean isTextAction(Action action) {
            return action.getId() == R.id.action_info || action.getId() == R.id.action_subscribe;
        }

        private static CharSequence getText(Context context, Action action) {
            if (action.getId() == R.id.action_info) {
                return context.getString(R.string.player_description_short);
            }

            boolean subscribed = action instanceof TwoStateAction && ((TwoStateAction) action).getIndex() == TwoStateAction.INDEX_ON;

            return context.getString(subscribed ?
                    R.string.player_subscribed_short :
                    R.string.action_subscribe);
        }

        private static void updateCount(ActionViewHolder vh) {
            CharSequence count = vh.mAction instanceof CountAction ? ((CountAction) vh.mAction).getCount() : getTooltip(vh);

            if (!TextUtils.isEmpty(count) && vh.mFocusableView.hasFocus()) {
                vh.mCount.setText(count);
                vh.mCount.setVisibility(View.VISIBLE);
                // Show it under the button
                vh.mCount.setTranslationY(vh.view.getResources().getDimensionPixelSize(R.dimen.player_button_count_offset));
            } else {
                vh.mCount.setVisibility(View.GONE);
            }
        }

        /**
         * MOD: the tooltip has the same look as the likes counter (the text under the focused button).
         * Not shown for the likes / dislikes (there is the counter), the text buttons (description, subscribe),
         * the channel and the playback buttons in the center (previous, play/pause, next): they are clear without it.
         */
        private static CharSequence getTooltip(ActionViewHolder vh) {
            Action action = vh.mAction;

            if (!vh.mTooltipsEnabled || action == null || action instanceof CountAction || isTextAction(action)
                    || action instanceof ChannelAction
                    || action instanceof PlaybackControlsRow.PlayPauseAction
                    || action instanceof PlaybackControlsRow.SkipPreviousAction
                    || action instanceof PlaybackControlsRow.SkipNextAction) {
                return null;
            }

            return vh.mAction.getLabel1();
        }

        /**
         * The color of the icon and the text follows the focus state of the button (see color/player_button_content),
         * the active buttons (liked, subscribed...) and the avatar keep their color.
         */
        private static void applyFocusState(ActionViewHolder vh, boolean hasFocus) {
            Context context = vh.view.getContext();
            boolean isAvatar = vh.mAction instanceof ChannelAction && ((ChannelAction) vh.mAction).isAvatar();
            boolean isActive = vh.mAction instanceof TwoStateAction
                    && ((TwoStateAction) vh.mAction).getIndex() == TwoStateAction.INDEX_ON;
            boolean isSubscribe = vh.mAction != null && vh.mAction.getId() == R.id.action_subscribe;

            ColorStateList content = androidx.core.content.ContextCompat.getColorStateList(context, R.color.player_button_content);

            if (isSubscribe && isActive) {
                vh.mLabel.setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.player_subscribed_text));
            } else {
                vh.mLabel.setTextColor(content);
            }

            ImageViewCompat.setImageTintList(vh.mIcon, isAvatar || isActive ? null : content);

            updateCount(vh);
        }

        @Override
        public void onUnbindViewHolder(ViewHolder viewHolder) {
            ActionViewHolder vh = (ActionViewHolder) viewHolder;
            vh.mIcon.setImageDrawable(null);
            vh.mLabel.setText(null);
            vh.mCount.setText(null);
            vh.mAction = null;
            vh.mFocusableView.setContentDescription(null);
        }

        @Override
        public void setOnClickListener(ViewHolder viewHolder,
                                       View.OnClickListener listener) {
            ((ActionViewHolder) viewHolder).mFocusableView.setOnClickListener(listener);
        }

        public void setOnLongClickListener(ViewHolder viewHolder,
                                       View.OnLongClickListener listener) {
            ((ActionViewHolder) viewHolder).mFocusableView.setOnLongClickListener(listener);
        }
    }
}
