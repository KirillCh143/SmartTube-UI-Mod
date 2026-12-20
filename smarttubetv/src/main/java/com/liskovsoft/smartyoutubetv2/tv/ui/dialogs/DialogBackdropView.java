package com.liskovsoft.smartyoutubetv2.tv.ui.dialogs;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface.SurfacePlaybackFragment;

/**
 * Background of a menu over the player: the menu colour on the whole screen except the video box,
 * which gets rounded corners this way (a SurfaceView can't be clipped).
 * Draws nothing when the video isn't placed next to the menu.
 */
public class DialogBackdropView extends View {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final Rect mVideoBox = new Rect();
    private final RectF mHole = new RectF();
    private final int[] mLocation = new int[2];
    private float mRadius;

    public DialogBackdropView(Context context) {
        super(context);
        init(context);
    }

    public DialogBackdropView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        mPaint.setColor(ContextCompat.getColor(context, R.color.dialog_backdrop));
        mRadius = context.getResources().getDimension(R.dimen.dialog_video_radius);
        mPath.setFillType(Path.FillType.EVEN_ODD);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        SurfacePlaybackFragment.setVideoBoxListener(this::invalidate);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        SurfacePlaybackFragment.setVideoBoxListener(null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        PlaybackView player = PlaybackPresenter.instance(getContext()).getView();

        if (!(player instanceof SurfacePlaybackFragment) || !((SurfacePlaybackFragment) player).getVideoBox(mVideoBox)) {
            return;
        }

        getLocationOnScreen(mLocation);
        mHole.set(mVideoBox.left - mLocation[0], mVideoBox.top - mLocation[1],
                mVideoBox.right - mLocation[0], mVideoBox.bottom - mLocation[1]);

        mPath.reset();
        mPath.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        mPath.addRoundRect(mHole, mRadius, mRadius, Path.Direction.CW);
        canvas.drawPath(mPath, mPaint);
    }
}
