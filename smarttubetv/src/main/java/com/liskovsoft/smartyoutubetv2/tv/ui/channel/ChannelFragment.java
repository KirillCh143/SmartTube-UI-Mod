package com.liskovsoft.smartyoutubetv2.tv.ui.channel;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.SearchBar;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.mediaserviceinterfaces.data.ChannelHeader;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelView;
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ChannelHeaderPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ChannelHeaderPresenter.ChannelHeaderCallback;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.MultipleRowsFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper;

public class ChannelFragment extends MultipleRowsFragment implements ChannelView {
    private static final String TAG = ChannelFragment.class.getSimpleName();
    private ChannelPresenter mChannelPresenter;
    private ProgressBarManager mProgressBarManager;
    private boolean mIsFragmentCreated;
    private CrashRestorer mCrashRestorer;
    private ChannelInfoRow mInfoRow;
    private ChannelHeaderCallback mSearchCallback;
    private SearchBar mSearchBar;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(null); // Real restore takes place in the presenter

        if (getContext() == null) {
            return;
        }

        mCrashRestorer = new CrashRestorer(getContext(), savedInstanceState);
        mIsFragmentCreated = true;
        mChannelPresenter = ChannelPresenter.instance(getContext());
        mChannelPresenter.setView(this);

        mProgressBarManager = new ProgressBarManager();

        mInfoRow = new ChannelInfoRow(new ChannelInfoRow.Callback() {
            @Override
            public void onSubscribeClicked() {
                mChannelPresenter.onSubscribeClicked();
            }

            @Override
            public void onAboutClicked() {
                mChannelPresenter.onAboutClicked();
            }
        });
        addHeader(mInfoRow, new ChannelInfoPresenter());

        // The search bar stays at the top of the page, above the scrolling rows (see onCreateView)
        if (MainUIData.instance(getContext()).isChannelSearchBarEnabled()) {
            mSearchCallback = new ChannelHeaderCallback() {
                @Override
                public void onSearchSettingsClicked() {
                    mChannelPresenter.onSearchSettingsClicked();
                }

                @Override
                public boolean onSearchSubmit(String query) {
                    return mChannelPresenter.onSearchSubmit(query);
                }

                @Override
                public String getChannelTitle() {
                    if (mChannelPresenter.getChannel() == null) {
                        return mChannelPresenter.getChannelTitle();
                    }

                    String author = mChannelPresenter.getChannel().getAuthor();
                    String title = mChannelPresenter.getChannel().getTitle();
                    String subs = mChannelPresenter.getChannel().subscriberCount;

                    return Helpers.toString(YouTubeHelper.createInfo(Helpers.firstNonNull(author, title), subs));
                }
            };
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View rows = super.onCreateView(inflater, container, savedInstanceState);

        FrameLayout frame = new FrameLayout(inflater.getContext());
        frame.addView(mSearchCallback != null ? createSearchAndRows(inflater, rows) : rows);
        frame.addView(createBackButton(inflater, frame));

        return frame;
    }

    /**
     * The back button doesn't scroll with the channel info: it stays where the avatar line is at the page top
     */
    private View createBackButton(LayoutInflater inflater, ViewGroup parent) {
        View back = inflater.inflate(R.layout.channel_back_button, parent, false);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(back.getLayoutParams());
        params.gravity = Gravity.TOP | Gravity.START;
        params.setMarginStart(getResources().getDimensionPixelSize(R.dimen.channel_back_start));
        params.topMargin = getResources().getDimensionPixelSize(mSearchCallback != null ? R.dimen.channel_back_top : R.dimen.channel_back_top_no_search);
        back.setLayoutParams(params);

        back.setOnClickListener(v -> {
            if (getActivity() != null) {
                getActivity().onBackPressed();
            }
        });

        // Right/Down: Subscribe when the channel info is shown, otherwise the selected video row
        back.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode != KeyEvent.KEYCODE_DPAD_RIGHT && keyCode != KeyEvent.KEYCODE_DPAD_DOWN) {
                return false;
            }

            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                VerticalGridView grid = getVerticalGridView();
                if (grid != null) {
                    grid.requestFocus(); // the selected row; the channel info row gives the focus to Subscribe
                }
            }

            return true;
        });

        return back;
    }

    private View createSearchAndRows(LayoutInflater inflater, View rows) {
        // NOTE: the root clips the rows: the channel info scrolls out under the search bar
        LinearLayout root = new LinearLayout(inflater.getContext());
        root.setOrientation(LinearLayout.VERTICAL);

        ChannelHeaderPresenter searchPresenter = new ChannelHeaderPresenter();
        Presenter.ViewHolder searchHolder = searchPresenter.onCreateViewHolder(root);
        searchPresenter.onBindViewHolder(searchHolder, mSearchCallback);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        // The rows start right under the search pill (the frame has the same margin below the pill as above it)
        searchParams.bottomMargin = -getResources().getDimensionPixelSize(R.dimen.lb_search_bar_padding_top);
        root.addView(searchHolder.view, searchParams);
        mSearchBar = searchHolder.view.findViewById(R.id.lb_search_bar);
        root.addView(rows, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupAlignment();
    }

    /**
     * The focused row of the videos is at the top (the channel info goes out of the screen),
     * the channel info (the first row) stays at the top edge.
     */
    private void setupAlignment() {
        VerticalGridView grid = getVerticalGridView();

        if (grid == null) {
            return;
        }

        grid.setWindowAlignment(BaseGridView.WINDOW_ALIGN_LOW_EDGE);
        grid.setWindowAlignmentOffset(getResources().getDimensionPixelSize(R.dimen.channel_rows_align_top));
        grid.setWindowAlignmentOffsetPercent(BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);
        grid.setItemAlignmentOffset(0);
        grid.setItemAlignmentOffsetPercent(BaseGridView.ITEM_ALIGN_OFFSET_PERCENT_DISABLED);
    }

    @Override
    public void clear() {
        super.clear();

        if (mInfoRow != null) {
            mInfoRow.reset();
            mInfoRow.setFallbackTitle(mChannelPresenter != null ? mChannelPresenter.getChannelTitle() : null);
        }

        updateSearchTitle();
        focusInfoRow();
    }

    private void updateSearchTitle() {
        if (mSearchBar != null && mSearchCallback != null) {
            String title = mSearchCallback.getChannelTitle();
            mSearchBar.setTitle(title != null ? title : getString(R.string.content_type_channel));
        }
    }

    /**
     * A new channel starts with the focus on Subscribe (the search bar is above it and would take the focus otherwise)
     */
    private void focusInfoRow() {
        VerticalGridView grid = getVerticalGridView();

        if (grid != null) {
            grid.post(() -> {
                setSelectedPosition(0, false);
                grid.requestFocus();
            });
        }
    }

    @Override
    public void setChannelHeader(ChannelHeader header, boolean isSubscribed) {
        if (mInfoRow != null) {
            mInfoRow.setFallbackTitle(mChannelPresenter.getChannelTitle());
            mInfoRow.setHeader(header, isSubscribed);
        }

        updateSearchTitle();
    }

    @Override
    public void setSubscribed(boolean isSubscribed) {
        if (mInfoRow != null) {
            mInfoRow.setSubscribed(isSubscribed);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        // Called when the activity is paused
        mCrashRestorer.persistHeaderIndex(outState, getPosition());
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        if (getActivity() == null) {
            return;
        }

        // Don't move to onCreateView
        mProgressBarManager.setRootView((ViewGroup) getActivity().findViewById(android.R.id.content).getRootView());

        mChannelPresenter.onViewInitialized();
        
        // Restore state after crash
        mCrashRestorer.restoreHeader((idx, video) -> {
            setPosition(idx);
        });
        mCrashRestorer.restorePlayback();
    }

    @Override
    protected VideoGroupPresenter getMainPresenter() {
        return ChannelPresenter.instance(getContext());
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mChannelPresenter.onViewDestroyed();
    }

    public void onFinish() {
        mChannelPresenter.onFinish();
    }

    @Override
    public void onResume() {
        super.onResume();

        if (!mIsFragmentCreated) {
            mChannelPresenter.onViewResumed();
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
}
