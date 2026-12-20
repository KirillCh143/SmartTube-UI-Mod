package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface;

import android.content.res.Resources;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.leanback.app.PlaybackSupportFragment;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout;
import com.google.android.exoplayer2.ui.AspectRatioFrameLayout.ResizeMode;
import com.google.android.exoplayer2.ui.SubtitleView;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerEngine;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Subclass of {@link PlaybackSupportFragment} that is responsible for providing a {@link SurfaceView}
 * and rendering video.
 */
public class SurfacePlaybackFragment extends PlaybackSupportFragment {
    private SurfaceWrapper mVideoSurfaceWrapper;
    private AspectRatioFrameLayout mVideoSurfaceRoot;
    private SubtitleView mLeanbackSubtitles;
    private int mSubtitlesPadding;
    private int mBackgroundResId;
    private float mAspectRatio;
    private float mPixelRatio = 1.0f;
    private float mVideoAspectRatio;
    // Dialog mode: the video is placed in a box next to a menu (see enterDialogMode)
    private boolean mIsDialogMode;
    private boolean mIsDialogOnLeft;
    private int mUserZoom = 100;
    private static Runnable sVideoBoxListener;

    @Override
    public View onCreateView(
            LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        ViewGroup root = (ViewGroup) super.onCreateView(inflater, container, savedInstanceState);
        if (root == null) {
            throw new IllegalStateException("Can't create root of SurfacePlaybackFragment");
        }
        mVideoSurfaceWrapper = (PlayerTweaksData.instance(getContext()).isTextureViewEnabled() ||
                PlayerData.instance(getContext()).getRotationAngle() != 0) ?
                new TextureViewWrapper(getContext(), root) : new SurfaceViewWrapper(getContext(), root);
        mVideoSurfaceRoot = root.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.surface_root);
        mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
        mVideoSurfaceRoot.setAspectRatioListener((targetAspectRatio, naturalAspectRatio, aspectRatioMismatch) -> scaleIfNeeded());
        mVideoSurfaceRoot.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> notifyVideoBox());
        mLeanbackSubtitles = root.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.leanback_subtitles);
        mSubtitlesPadding = mLeanbackSubtitles.getPaddingLeft();
        setBackgroundType(PlaybackSupportFragment.BG_LIGHT);
        return root;
    }

    /**
     * Adds {@link SurfaceHolder.Callback} to {@link SurfaceView}.
     */
    public void setSurfaceHolderCallback(SurfaceHolder.Callback callback) {
        if (mVideoSurfaceWrapper != null) {
            mVideoSurfaceWrapper.setSurfaceHolderCallback(callback);
        }
    }

    @Override
    protected void onVideoSizeChanged(int width, int height) {
        mVideoAspectRatio = ((float) width) / height;
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());

        if (mIsDialogMode) {
            applyDialogBox();
        }
    }

    /**
     * Returns the surface view.
     */
    public View getSurfaceView() {
        return mVideoSurfaceWrapper.getSurfaceView();
    }

    @Override
    public void onDestroyView() {
        mVideoSurfaceWrapper = null;
        super.onDestroyView();
    }

    /** Returns the {@link ResizeMode}. */
    protected @ResizeMode int getResize() {
        return mVideoSurfaceRoot.getResizeMode();
    }

    /**
     * Sets the {@link ResizeMode}.
     *
     * @param resizeMode The {@link ResizeMode}.
     */
    protected void setResize(@ResizeMode int resizeMode) {
        mVideoSurfaceRoot.setResizeMode(resizeMode);
    }

    protected void setZoom(int percents) {
        if (mIsDialogMode) {
            mUserZoom = percents; // applied when the menu is closed
            return;
        }

        mVideoSurfaceRoot.setZoom(percents);
    }

    protected void setAspect(float aspectRatio) {
        mAspectRatio = aspectRatio;
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());

        if (mIsDialogMode) {
            applyDialogBox();
        }
    }

    /**
     * A menu is shown on the side: the video goes to a box in the rest of the screen, with margins.
     * The menu window draws its background around the box with rounded corners (see DialogBackdropView).
     */
    protected void enterDialogMode(boolean dialogOnLeft) {
        if (mVideoSurfaceRoot == null) {
            return;
        }

        if (!mIsDialogMode) {
            mUserZoom = mVideoSurfaceRoot.getZoom();
        }

        mIsDialogMode = true;
        mIsDialogOnLeft = dialogOnLeft;
        mVideoSurfaceRoot.setZoom(100);
        applyDialogBox();
    }

    protected void exitDialogMode() {
        if (!mIsDialogMode || mVideoSurfaceRoot == null) {
            return;
        }

        mIsDialogMode = false;

        setBox(mVideoSurfaceRoot, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER, 0, 0);
        mVideoSurfaceRoot.setZoom(mUserZoom);
        setBox(mLeanbackSubtitles, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER, 0, 0);
        ViewUtil.setPadding(mLeanbackSubtitles, mSubtitlesPadding);

        notifyVideoBox();
    }

    public boolean isDialogMode() {
        return mIsDialogMode;
    }

    /**
     * The video rect on the screen in the dialog mode
     */
    public boolean getVideoBox(Rect out) {
        if (!mIsDialogMode || mVideoSurfaceRoot == null || mVideoSurfaceRoot.getWidth() == 0) {
            return false;
        }

        int[] location = new int[2];
        mVideoSurfaceRoot.getLocationOnScreen(location);
        out.set(location[0], location[1], location[0] + mVideoSurfaceRoot.getWidth(), location[1] + mVideoSurfaceRoot.getHeight());

        return true;
    }

    /**
     * Called when the video box moves or the dialog mode ends (the menu window redraws its background)
     */
    public static void setVideoBoxListener(Runnable listener) {
        sVideoBoxListener = listener;
    }

    private static void notifyVideoBox() {
        if (sVideoBoxListener != null) {
            sVideoBoxListener.run();
        }
    }

    private void applyDialogBox() {
        View parent = (View) mVideoSurfaceRoot.getParent();

        if (parent == null) {
            return;
        }

        if (parent.getWidth() == 0 || parent.getHeight() == 0) {
            parent.post(() -> {
                if (mIsDialogMode) {
                    applyDialogBox();
                }
            });
            return;
        }

        Resources res = getResources();
        int panelWidth = res.getDimensionPixelSize(androidx.leanback.preference.R.dimen.lb_settings_pane_width);
        int marginOuter = res.getDimensionPixelSize(com.liskovsoft.smartyoutubetv2.tv.R.dimen.dialog_video_margin_outer);
        int marginInner = res.getDimensionPixelSize(com.liskovsoft.smartyoutubetv2.tv.R.dimen.dialog_video_margin_inner);
        int marginVertical = res.getDimensionPixelSize(com.liskovsoft.smartyoutubetv2.tv.R.dimen.dialog_video_margin_vertical);

        int boxWidth = parent.getWidth() - panelWidth - marginOuter - marginInner;
        int boxHeight = parent.getHeight() - marginVertical * 2;
        float aspect = calculateAspectRatio() > 0 ? calculateAspectRatio() : 16 / 9f;

        int width = boxWidth;
        int height = Math.round(width / aspect);

        if (height > boxHeight) {
            height = boxHeight;
            width = Math.round(height * aspect);
        }

        int sideMargin = marginOuter + (boxWidth - width) / 2;
        int gravity = (mIsDialogOnLeft ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL;

        setBox(mVideoSurfaceRoot, width, height, gravity, mIsDialogOnLeft ? 0 : sideMargin, mIsDialogOnLeft ? sideMargin : 0);
        // Subtitles: over the video box, the side paddings scaled like the video
        setBox(mLeanbackSubtitles, width, height, gravity, mIsDialogOnLeft ? 0 : sideMargin, mIsDialogOnLeft ? sideMargin : 0);
        ViewUtil.setPadding(mLeanbackSubtitles, mSubtitlesPadding * width / parent.getWidth());
    }

    private static void setBox(View view, int width, int height, int gravity, int marginStart, int marginEnd) {
        if (view == null || !(view.getLayoutParams() instanceof FrameLayout.LayoutParams)) {
            return;
        }

        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        params.width = width;
        params.height = height;
        params.gravity = gravity;
        params.leftMargin = marginStart;
        params.rightMargin = marginEnd;
        view.setLayoutParams(params);
    }

    protected void setRotation(int angle) {
        if (Helpers.floatEquals(mVideoSurfaceRoot.getRotation(), angle) || mVideoSurfaceWrapper == null) {
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper) {
            mVideoSurfaceRoot.setRotation(angle);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setRotation(angle);

            ((PlayerEngine) this).restartEngine();
        }
    }

    protected void setFlipEnabled(boolean enabled) {
        float scaleX = enabled ? -1f : 1f;

        if (Helpers.floatEquals(mVideoSurfaceRoot.getScaleX(), scaleX) || mVideoSurfaceWrapper == null) {
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper) {
            mVideoSurfaceRoot.setScaleX(scaleX);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setScaleX(scaleX);

            ((PlayerEngine) this).restartEngine();
        }
    }

    private void scaleIfNeeded() {
        if (!(mVideoSurfaceWrapper instanceof TextureViewWrapper)) {
            return;
        }

        if (mVideoSurfaceRoot.getWidth() == 0 || mVideoSurfaceRoot.getHeight() == 0) {
            return;
        }

        float angle = mVideoSurfaceRoot.getRotation();

        int width, height;

        if (Helpers.floatEquals(angle, 90) || Helpers.floatEquals(angle, 270)) {
            float ratio = mVideoSurfaceRoot.getWidth() / ((float) mVideoSurfaceRoot.getHeight());

            width = mVideoSurfaceRoot.getHeight();
            height = (int) (mVideoSurfaceRoot.getHeight() / ratio);
        } else {
            width = mVideoSurfaceRoot.getWidth();
            height = mVideoSurfaceRoot.getHeight();
        }

        // https://stackoverflow.com/questions/52196362/how-resize-textureview-to-fullscreen-when-rotation-90
        View textureView = mVideoSurfaceWrapper.getSurfaceView();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) textureView.getLayoutParams();
        params.width = width;
        params.height = height;
        params.gravity = Gravity.CENTER;
        textureView.setLayoutParams(params);
    }

    protected void setPixelRatio(float pixelRatio) {
        mPixelRatio = pixelRatio;
    }

    /**
     * Setup player's background used when controls are showed.
     * @param resId background
     */
    protected void setBackgroundResource(int resId) {
        if (resId <= 0 || mBackgroundResId == resId) {
            return;
        }

        View backgroundView = (View) Helpers.getField(this, "mBackgroundView");

        if (backgroundView != null) {
            backgroundView.setBackgroundResource(resId);
            mBackgroundResId = resId;
        }
    }

    protected void setGravity(int gravity) {
        ViewUtil.setGravity(mVideoSurfaceRoot, gravity);

        scaleSubtitles(gravity);
    }

    private void scaleSubtitles(int gravity) {
        if ((gravity & Gravity.START) == Gravity.START) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.START);
        } else if ((gravity & Gravity.END) == Gravity.END) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.END);
        } else if ((gravity & Gravity.CENTER) == Gravity.CENTER) {
            scaleSubtitles(ViewGroup.LayoutParams.MATCH_PARENT, mSubtitlesPadding, Gravity.CENTER);
        }
    }

    private void scaleSubtitles(int width, int padding, int gravity) {
        ViewUtil.setWidth(mLeanbackSubtitles, width);
        ViewUtil.setPadding(mLeanbackSubtitles, padding);
        ViewUtil.setGravity(mLeanbackSubtitles, gravity);
    }

    private int scaleSubsWidth() {
        View parent = (View) mLeanbackSubtitles.getParent();
        return parent.getWidth() / 100 * calculateZoom();
    }

    private int scaleSubsPadding() {
        return mSubtitlesPadding / 100 * calculateZoom();
    }

    private int calculateZoom() {
        View parent = (View) mLeanbackSubtitles.getParent();
        int widthRatio = mVideoSurfaceRoot.getWidth() * 100 / parent.getWidth();
        return mVideoSurfaceRoot.getZoom() * widthRatio / 100;
    }

    private float calculateAspectRatio() {
        return (mAspectRatio == 0 ? mVideoAspectRatio : mAspectRatio) * mPixelRatio;
    }
}
