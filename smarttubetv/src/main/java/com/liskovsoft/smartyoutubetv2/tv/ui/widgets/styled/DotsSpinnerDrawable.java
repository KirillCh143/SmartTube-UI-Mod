package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.styled;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Loading indicator: 12 dots on a circle with a fading tail that rotates clockwise in discrete steps.
 */
public class DotsSpinnerDrawable extends Drawable implements Animatable {
    private static final int DOTS = 12;
    private static final long CYCLE_MS = 1200;
    // Index of the brightest (head) dot, clockwise from 12 o'clock: 7 = 7 o'clock, as in the reference spinner.
    // The dots behind it (counterclockwise) fade linearly from 100% to 0% opacity.
    private static final int HEAD = 7;
    private static final float RING_RADIUS = 47f / 220f;
    private static final float DOT_RADIUS = 10.5f / 220f;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator mAnimator;
    private int mStep;

    public DotsSpinnerDrawable() {
        mAnimator = ValueAnimator.ofInt(0, DOTS);
        mAnimator.setDuration(CYCLE_MS);
        mAnimator.setInterpolator(new LinearInterpolator());
        mAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mAnimator.addUpdateListener(a -> {
            int step = (int) a.getAnimatedValue() % DOTS;
            if (step != mStep) {
                mStep = step;
                invalidateSelf();
            }
        });
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect b = getBounds();
        float size = Math.min(b.width(), b.height());
        float cx = b.exactCenterX();
        float cy = b.exactCenterY();
        float ring = size * RING_RADIUS;
        float radius = size * DOT_RADIUS;

        for (int i = 0; i < DOTS; i++) {
            int behind = ((HEAD + mStep - i) % DOTS + DOTS) % DOTS; // 0 = head
            int alpha = Math.round(255f * (DOTS - 1 - behind) / (DOTS - 1));
            double angle = Math.toRadians(i * 360.0 / DOTS);
            mPaint.setARGB(alpha, 255, 255, 255);
            canvas.drawCircle(cx + (float) (ring * Math.sin(angle)), cy - (float) (ring * Math.cos(angle)), radius, mPaint);
        }
    }

    @Override
    public void start() {
        if (!mAnimator.isStarted()) {
            mAnimator.start();
        }
    }

    @Override
    public void stop() {
        mAnimator.cancel();
    }

    @Override
    public boolean isRunning() {
        return mAnimator.isRunning();
    }

    @Override
    public int getIntrinsicWidth() {
        return 300;
    }

    @Override
    public int getIntrinsicHeight() {
        return 300;
    }

    @Override
    public void setAlpha(int alpha) {
        mPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
