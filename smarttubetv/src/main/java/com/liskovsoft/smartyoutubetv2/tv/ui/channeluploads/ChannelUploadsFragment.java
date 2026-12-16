package com.liskovsoft.smartyoutubetv2.tv.ui.channeluploads;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.VerticalGridPresenter;
import androidx.leanback.widget.VerticalGridView;
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistHeader;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelUploadsView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.PlaylistVideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.VideoGridFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;

public class ChannelUploadsFragment extends VideoGridFragment implements ChannelUploadsView {
    private static final String SELECTED_ITEM_INDEX = "SelectedItemIndex";
    private ProgressBarManager mProgressBarManager;
    private ChannelUploadsPresenter mChannelUploadsPresenter;
    private boolean mIsFragmentCreated;
    private int mRestoredItemIndex = -1;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(null); // Real restore takes place in the presenter

        mRestoredItemIndex = savedInstanceState != null ? savedInstanceState.getInt(SELECTED_ITEM_INDEX, -1) : -1;
        mIsFragmentCreated = true;
        mChannelUploadsPresenter = ChannelUploadsPresenter.instance(getContext());
        mChannelUploadsPresenter.setView(this);

        mProgressBarManager = new ProgressBarManager();
    }

    @Override
    protected VideoGroupPresenter getMainPresenter() {
        return ChannelUploadsPresenter.instance(getContext());
    }

    /**
     * Playlist page: a list of the videos (one column), the playlist info is on the left
     */
    @Override
    protected LongClickPresenter createCardPresenter() {
        return new PlaylistVideoCardPresenter();
    }

    @Override
    protected int getColumnsNum() {
        return 1;
    }

    /**
     * No shadow wrapper around the list items (it's wrap_content: a long title stretched the item beyond the list)
     */
    @Override
    protected void onSetupGridPresenter(VerticalGridPresenter presenter) {
        presenter.setShadowEnabled(false);
        presenter.enableChildRoundedCorners(false);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Not robust. Because tab content often changed after reloading.
        outState.putInt(SELECTED_ITEM_INDEX, getPosition());
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        // Don't move to onCreateView
        mProgressBarManager.setRootView((ViewGroup) getActivity().findViewById(android.R.id.content).getRootView());

        setupHeader(getActivity());

        mChannelUploadsPresenter.onViewInitialized();

        // Restore state after crash
        setPosition(mRestoredItemIndex);
        mRestoredItemIndex = -1;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupList();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mChannelUploadsPresenter.onViewDestroyed();
    }

    public void onFinish() {
        mChannelUploadsPresenter.onFinish();
    }

    @Override
    public void onResume() {
        super.onResume();

        if (!mIsFragmentCreated) {
            mChannelUploadsPresenter.onViewResumed();
        }

        mIsFragmentCreated = false;
    }

    @Override
    public void showProgressBar(boolean show) {
        if (show) {
            mProgressBarManager.show();
        } else {
            mProgressBarManager.hide();
        }
    }

    @Override
    public void setHeader(String title, int privacy, String owner, String videoCount) {
        Activity activity = getActivity();

        if (activity == null) {
            return;
        }

        TextView titleView = activity.findViewById(R.id.playlist_title);
        TextView metaText = activity.findViewById(R.id.playlist_meta_text);
        View privacyView = activity.findViewById(R.id.playlist_privacy);
        ImageView privacyIcon = activity.findViewById(R.id.playlist_privacy_icon);
        TextView privacyText = activity.findViewById(R.id.playlist_privacy_text);

        if (titleView == null || metaText == null || privacyView == null || privacyIcon == null || privacyText == null) {
            return;
        }

        titleView.setText(title);

        // Owner • N videos
        StringBuilder meta = new StringBuilder();
        appendMeta(meta, owner);
        appendMeta(meta, videoCount);
        metaText.setText(meta);
        metaText.setVisibility(meta.length() > 0 ? View.VISIBLE : View.GONE);

        // Privacy on the next line
        int iconResId = 0;
        int privacyResId = 0;

        switch (privacy) {
            case PlaylistHeader.PRIVACY_PUBLIC:
                iconResId = R.drawable.ic_privacy_public;
                privacyResId = R.string.playlist_privacy_public;
                break;
            case PlaylistHeader.PRIVACY_UNLISTED:
                iconResId = R.drawable.ic_privacy_unlisted;
                privacyResId = R.string.playlist_privacy_unlisted;
                break;
            case PlaylistHeader.PRIVACY_PRIVATE:
                iconResId = R.drawable.ic_privacy_private;
                privacyResId = R.string.playlist_privacy_private;
                break;
        }

        if (iconResId != 0) {
            privacyIcon.setImageResource(iconResId);
            privacyText.setText(privacyResId);
            privacyView.setVisibility(View.VISIBLE);
        } else {
            privacyView.setVisibility(View.GONE);
        }
    }

    private static void appendMeta(StringBuilder meta, String part) {
        if (TextUtils.isEmpty(part)) {
            return;
        }

        if (meta.length() > 0) {
            meta.append(" \u2022 ");
        }

        // Wrap only between the parts ("44 videos" stays on one line)
        meta.append(part.trim().replace(' ', '\u00A0'));
    }

    private void setupHeader(Activity activity) {
        View backButton = activity.findViewById(R.id.playlist_back_button);
        View playAllButton = activity.findViewById(R.id.playlist_play_all);

        if (backButton != null) {
            backButton.setOnClickListener(v -> activity.onBackPressed());
        }

        if (playAllButton != null) {
            playAllButton.setOnClickListener(v -> mChannelUploadsPresenter.playAll());
        }
    }

    /**
     * The list starts at the title's level, the focused video stays near the top.
     */
    private void setupList() {
        VerticalGridView list = getBrowseGrid();

        if (list == null) {
            return;
        }

        int top = getResources().getDimensionPixelSize(R.dimen.playlist_list_top);
        list.setPadding(0, top, 0, list.getPaddingBottom());
        list.setVerticalSpacing(getResources().getDimensionPixelSize(R.dimen.playlist_list_spacing));
        list.setWindowAlignment(VerticalGridView.WINDOW_ALIGN_NO_EDGE);
        list.setWindowAlignmentOffset(top);
        list.setWindowAlignmentOffsetPercent(VerticalGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);
        list.setItemAlignmentOffsetPercent(0);
    }
}
