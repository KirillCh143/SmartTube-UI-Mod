package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * MOD: one button of the player controls.<br/>
 * The text under the button (likes count or the tooltip) doesn't change the size of the button:
 * it may be wider than the button and is kept inside the screen.
 */
public class PlayerButtonView extends FrameLayout {
    private View mHint;
    private final int[] mLocation = new int[2];

    public PlayerButtonView(Context context) {
        super(context);
    }

    public PlayerButtonView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public PlayerButtonView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mHint = findViewById(R.id.count);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int maxWidth = 0;
        int maxHeight = 0;

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);

            if (child == mHint || child.getVisibility() == GONE) {
                continue;
            }

            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
            LayoutParams lp = (LayoutParams) child.getLayoutParams();
            maxWidth = Math.max(maxWidth, child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin);
            maxHeight = Math.max(maxHeight, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
        }

        maxWidth = Math.max(maxWidth + getPaddingLeft() + getPaddingRight(), getSuggestedMinimumWidth());
        maxHeight = Math.max(maxHeight + getPaddingTop() + getPaddingBottom(), getSuggestedMinimumHeight());

        setMeasuredDimension(resolveSize(maxWidth, widthMeasureSpec), resolveSize(maxHeight, heightMeasureSpec));

        if (mHint != null && mHint.getVisibility() != GONE) {
            int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            mHint.measure(unspecified, unspecified);
        }
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        keepHintOnScreen();
    }

    /**
     * The hint is centered under the button, but it doesn't go out of the screen (the buttons near the edges)
     */
    private void keepHintOnScreen() {
        if (mHint == null || mHint.getVisibility() == GONE) {
            return;
        }

        mHint.setTranslationX(0);

        int screenWidth = getRootView().getWidth();

        if (screenWidth <= 0) {
            return;
        }

        int margin = getResources().getDimensionPixelSize(R.dimen.player_side_padding);
        getLocationInWindow(mLocation);
        int hintLeft = mLocation[0] + mHint.getLeft();
        int hintRight = hintLeft + mHint.getMeasuredWidth();

        if (hintRight > screenWidth - margin) {
            mHint.setTranslationX(screenWidth - margin - hintRight);
        } else if (hintLeft < margin) {
            mHint.setTranslationX(margin - hintLeft);
        }
    }
}
