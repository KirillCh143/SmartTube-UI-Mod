package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

/**
 * The frame of a browse page has the full screen width, but it is shifted to the right by the width of the sidebar.<br/>
 * This layout moves its content to the center of the visible part of the page.<br/>
 * The shift is applied at the moment of drawing (using the actual position of the page), so the content follows
 * the sidebar expand/collapse animation without any lag.
 */
public class CenteredPageFrameLayout extends FrameLayout {
    private float mDrawnShift = Float.NaN;
    private final ViewTreeObserver.OnPreDrawListener mPreDrawListener = () -> {
        if (getShift() != mDrawnShift) {
            invalidate();
        }

        return true;
    };

    public CenteredPageFrameLayout(Context context) {
        super(context);
    }

    public CenteredPageFrameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public CenteredPageFrameLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        getViewTreeObserver().addOnPreDrawListener(mPreDrawListener);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (getViewTreeObserver().isAlive()) {
            getViewTreeObserver().removeOnPreDrawListener(mPreDrawListener);
        }

        super.onDetachedFromWindow();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        mDrawnShift = getShift();

        canvas.save();
        canvas.translate(mDrawnShift, 0);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    private float getShift() {
        View parent = getParent() instanceof View ? (View) getParent() : null;

        return parent != null ? -Math.max(parent.getLeft(), 0) / 2f : 0;
    }
}
