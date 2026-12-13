package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * "Skeleton" of a page that is shown while the content is loading (pulsing grey blocks).<br/>
 * The geometry (in dp, 1920x1080 screen at 320dpi) follows the schematic views of the TV design.<br/>
 * The coordinates are relative to the start of the page content.
 */
public class SkeletonView extends View {
    public static final int TYPE_ROWS = 0;
    public static final int TYPE_GRID = 1;
    public static final int TYPE_CHANNELS = 2;
    public static final int TYPE_SHORTS = 3;
    public static final int TYPE_SEARCH = 4;

    private static final int COLOR = 0xFF2A2A2A;
    private static final int DIVIDER_COLOR = 0xFF2A2A2A;

    // Cards
    private static final float CARD_W = 270f;
    private static final float CARD_H = 148f;
    private static final float CARD_PITCH = 289f;
    private static final float RADIUS = 6.5f;
    private static final float BAR_H = 26.8f;

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final float mDensity;
    private int mType = TYPE_ROWS;
    private boolean mListLoaded;
    private final int mBackgroundColor;
    private java.util.function.IntSupplier mTypeSupplier;
    private float mContentStart;
    private ValueAnimator mAnimator;

    public SkeletonView(Context context) {
        super(context);
        mDensity = context.getResources().getDisplayMetrics().density;
        mBackgroundColor = androidx.core.content.ContextCompat.getColor(context,
                com.liskovsoft.sharedutils.helpers.Helpers.getThemeAttr(context, com.liskovsoft.smartyoutubetv2.tv.R.attr.shelfBackground));
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * Channels page: the list of the channels has arrived, only the grid on the right is still loading
     */
    public void setListLoaded(boolean loaded) {
        mListLoaded = loaded;
        invalidate();
    }

    /**
     * The page may be switched while the skeleton is on the screen: the type is polled on each frame
     */
    public void setTypeSupplier(java.util.function.IntSupplier supplier) {
        mTypeSupplier = supplier;
    }

    public void setType(int type) {
        if (type != mType) {
            mListLoaded = false;
        }
        mType = type;
        invalidate();
    }

    /** Left edge of the page content, px */
    public void setContentStart(int px) {
        mContentStart = px;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        mAnimator = ValueAnimator.ofFloat(0.55f, 1f);
        mAnimator.setDuration(800);
        mAnimator.setRepeatMode(ValueAnimator.REVERSE);
        mAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mAnimator.setInterpolator(new LinearInterpolator());
        mAnimator.addUpdateListener(a -> {
            mPaint.setAlpha(Math.round(255 * (float) a.getAnimatedValue()));
            invalidate();
        });
        mAnimator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();

        if (mAnimator != null) {
            mAnimator.cancel();
            mAnimator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mTypeSupplier != null) {
            int type = mTypeSupplier.getAsInt();
            if (type != mType) {
                setType(type);
            }
        }

        mPaint.setColor(COLOR);
        // setColor() resets alpha: restore the pulse value
        if (mAnimator != null) {
            mPaint.setAlpha(Math.round(255 * (float) mAnimator.getAnimatedValue()));
        }

        canvas.save();
        canvas.translate(mContentStart, 0);

        switch (mType) {
            case TYPE_CHANNELS:
                drawChannels(canvas);
                break;
            case TYPE_SEARCH:
                drawSearch(canvas);
                break;
            case TYPE_SHORTS:
                drawShorts(canvas);
                break;
            case TYPE_GRID:
                drawCardRows(canvas, false);
                break;
            default:
                drawCardRows(canvas, true);
        }

        canvas.restore();
    }

    private void drawCardRows(Canvas canvas, boolean withTitles) {
        float rowPitch = 316.8f;
        float cardsTop = 121f;

        for (int row = 0; row < 3; row++) {
            float top = cardsTop + row * rowPitch;

            if (top > getHeight() / mDensity) {
                break;
            }

            if (withTitles) {
                round(canvas, 0, top - 41f, 178.7f, BAR_H);
            }

            drawCardsLine(canvas, 0, top);
        }
    }

    /** Cards with two lines of text under each of them */
    private void drawCardsLine(Canvas canvas, float left, float top) {
        float width = (getWidth() - mContentStart) / mDensity;

        for (float x = left; x < width; x += CARD_PITCH) {
            round(canvas, x, top, CARD_W, CARD_H);
            round(canvas, x, top + 157.8f, 239.7f, BAR_H);
            round(canvas, x, top + 193.6f, 141.3f, BAR_H);
        }
    }

    /** Vertical cards: the preview and the title (two lines) + the author */
    private void drawShorts(Canvas canvas) {
        float width = (getWidth() - mContentStart) / mDensity;
        float height = getHeight() / mDensity;

        for (float top = 105f; top < height; top += 318.5f) {
            for (float x = 0; x < width; x += 143f) {
                round(canvas, x, top, 125f, 208.5f);
                round(canvas, x, top + 222f, 112f, 18f);
                round(canvas, x, top + 243f, 84f, 18f);
                round(canvas, x, top + 272f, 96f, 14f);
            }
        }
    }

    /** Search results: the view is placed inside of the results frame (its top is moved with the page) */
    private void drawSearch(Canvas canvas) {
        float width = getWidth() / mDensity;

        // Header of the row
        round(canvas, 0, 20.5f, 271f, 22f);

        for (float x = 0; x < width; x += 287.5f) {
            round(canvas, x, 56f, 270f, 148f);
            round(canvas, x, 56f + 163f, 250f, 20f);
            round(canvas, x, 56f + 187f, 180f, 20f);
            round(canvas, x, 56f + 212f, 100f, 13f);
        }
    }

    private void drawChannels(Canvas canvas) {
        float height = getHeight() / mDensity;

        if (!mListLoaded) {
            // The page behind has no list yet: its own divider sits at the wrong place, cover it
            mPaint.setColor(mBackgroundColor);
            mPaint.setAlpha(255);
            mRect.set(0, 84f * mDensity, getWidth(), getHeight());
            canvas.drawRect(mRect, mPaint);
            mPaint.setColor(COLOR);
            mPaint.setAlpha(mAnimator != null ? Math.round(255 * (float) mAnimator.getAnimatedValue()) : 255);

            // List of the channels
            for (float y = 99.5f; y < height; y += 40.1f) {
                round(canvas, 9.1f, y, 241.9f, 30.5f);
            }

            // Divider
            mPaint.setColor(DIVIDER_COLOR);
            mRect.set(259f * mDensity, 84f * mDensity, 260f * mDensity, getHeight());
            canvas.drawRect(mRect, mPaint);
            mPaint.setColor(COLOR);
        }

        // Grid
        float width = (getWidth() - mContentStart) / mDensity;
        for (float top = 105f; top < height; top += 246.2f) {
            for (float x = 274.5f; x < width; x += CARD_PITCH) {
                round(canvas, x, top, CARD_W, CARD_H);
                round(canvas, x, top + 157.9f, 239.7f, BAR_H);
                round(canvas, x, top + 193.7f, 141.3f, BAR_H);
            }
        }
    }

    private void round(Canvas canvas, float left, float top, float width, float height) {
        mRect.set(left * mDensity, top * mDensity, (left + width) * mDensity, (top + height) * mDensity);
        canvas.drawRoundRect(mRect, RADIUS * mDensity, RADIUS * mDensity, mPaint);
    }
}
