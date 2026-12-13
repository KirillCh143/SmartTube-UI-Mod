package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

import androidx.core.content.ContextCompat;
import androidx.leanback.app.BrowseFragment;
import androidx.leanback.app.VerticalGridFragment;

import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Manager for showing/hiding progress bar widget. This class lets user specify an initial
 * delay after which the progress bar will be shown. This is currently being used in
 * {@link BrowseFragment} & {@link VerticalGridFragment} to show {@link ProgressBar}
 * while the data is being loaded.
 */
public final class ProgressBarManager {
    // Default delay for progress bar widget.
    private static final long SHOW_DELAY_MS = 500;
    private static final long HIDE_DELAY_MS = 50;
    private long mHideTimeMs;
    
    ViewGroup rootView;
    View mProgressBarView;
    boolean mEnableProgressBar = true;
    boolean mUserProvidedProgressBar;
    boolean mIsShowing;
    private int mPosition = Gravity.CENTER;
    private int mHorizontalOffset;
    private java.util.function.Function<ViewGroup, View> mViewFactory;
    private long mShowDelayMs = SHOW_DELAY_MS;

    private final Runnable showRunnable = new Runnable() {
        @Override
        public void run() {
            if (!mEnableProgressBar || (!mUserProvidedProgressBar && rootView == null)) {
                return;
            }

            if (mIsShowing) {
                if (mProgressBarView == null) {
                    if (mViewFactory != null) {
                        // Custom view (e.g. the page skeleton) is placed by the factory
                        mProgressBarView = mViewFactory.apply(rootView);
                    } else {
                        mProgressBarView = createProgressBar(rootView, mPosition);
                        mProgressBarView.setTranslationX(mHorizontalOffset);
                    }
                } else if (mUserProvidedProgressBar) {
                    mProgressBarView.setVisibility(View.VISIBLE);
                }
            }
        }
    };

    private final Runnable hideRunnable = new Runnable() {
        @Override
        public void run() {
            if (mUserProvidedProgressBar) {
                mProgressBarView.setVisibility(View.INVISIBLE);
            } else if (mProgressBarView != null) {
                rootView.removeView(mProgressBarView);
                mProgressBarView = null;
            }
        }
    };

    private static View createProgressBar(ViewGroup rootView, int position) {
        ProgressBar progressBarView = new ProgressBar(
                rootView.getContext(), null, android.R.attr.progressBarStyleLarge);
        progressBarView.setIndeterminate(true);
        progressBarView.setIndeterminateDrawable(
                ContextCompat.getDrawable(rootView.getContext(), R.drawable.progress_large_holo));

        FrameLayout.LayoutParams progressBarParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        progressBarParams.gravity = position;
        rootView.addView(progressBarView, progressBarParams);

        return progressBarView;
    }

    /**
     * Sets the root view on which the progress bar will be attached. This class assumes the
     * root view to be {@link FrameLayout} in order to position the progress bar widget
     * in the center of the screen.
     *
     * @param rootView view that will contain the progress bar.
     */
    public void setRootView(ViewGroup rootView) {
        this.rootView = rootView;
    }

    /**
     * Displays the progress bar.
     */
    public void show() {
        if (mEnableProgressBar) {
            mIsShowing = true;
            Utils.removeCallbacks(hideRunnable);
            Utils.postDelayed(showRunnable, System.currentTimeMillis() - mHideTimeMs > HIDE_DELAY_MS ? mShowDelayMs : 0);
        }
    }

    /**
     * Hides the progress bar.
     */
    public void hide() {
        mHideTimeMs = System.currentTimeMillis();
        mIsShowing = false;
        Utils.removeCallbacks(showRunnable);
        Utils.postDelayed(hideRunnable, HIDE_DELAY_MS);
    }

    public boolean isShowing() {
        return mIsShowing;
    }

    /**
     * Sets a custom view to be shown in place of the default {@link ProgressBar}. This
     * view must have a parent. Once set, we maintain the visibility property of this view.
     *
     * @param progressBarView custom view that will be shown to indicate progress.
     */
    public void setProgressBarView(View progressBarView) {
        if (progressBarView.getParent() == null) {
            throw new IllegalArgumentException("Must have a parent");
        }

        this.mProgressBarView = progressBarView;
        this.mProgressBarView.setVisibility(View.INVISIBLE);
        mUserProvidedProgressBar = true;
    }

    /**
     * Disables progress bar.
     */
    public void disableProgressBar() {
        mEnableProgressBar = false;
    }

    /**
     * Enables progress bar.
     */
    public void enableProgressBar() {
        mEnableProgressBar = true;
    }

    /**
     * Creates (adds to the root view) the view shown instead of the spinner. Called each time the loading indicator appears.
     */
    public void setViewFactory(java.util.function.Function<ViewGroup, View> factory, long showDelayMs) {
        mViewFactory = factory;
        mShowDelayMs = showDelayMs;
    }

    public void setPosition(int position) {
        mPosition = position;
    }

    /**
     * Shifts the progress bar horizontally relative to the center of the root view<br/>
     * (e.g. to keep it in the center of the content area that is placed to the right of the sidebar).
     */
    public void setHorizontalOffset(int offsetPx) {
        mHorizontalOffset = offsetPx;

        if (mProgressBarView != null && mViewFactory == null) {
            mProgressBarView.setTranslationX(offsetPx);
        }
    }

    public static void setup(androidx.leanback.app.ProgressBarManager manager, ViewGroup rootView) {
        if (rootView != null) {
            manager.setProgressBarView(createProgressBar(rootView, Gravity.CENTER));
        }
    }
}
