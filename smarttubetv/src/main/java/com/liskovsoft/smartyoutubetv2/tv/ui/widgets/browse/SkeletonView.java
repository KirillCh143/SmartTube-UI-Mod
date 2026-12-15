package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Pair;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;

/**
 * "Skeleton" of a page that is shown while the content is loading (pulsing grey blocks).<br/>
 * The geometry (in dp, 1920x1080 screen at 320dpi) follows the schematic views of the TV design.<br/>
 * The coordinates are relative to the start of the page content.<br/>
 * The cards take the real size of the cards (video grid scale, stretched to fill the row), the text under them doesn't scale.
 */
public class SkeletonView extends View {
    public static final int TYPE_ROWS = 0;
    public static final int TYPE_GRID = 1;
    public static final int TYPE_CHANNELS = 2;
    public static final int TYPE_SHORTS = 3;
    public static final int TYPE_SEARCH = 4;

    private static final int COLOR = 0xFF2A2A2A;
    private static final int DIVIDER_COLOR = 0xFF2A2A2A;

    // Cards (the design values, at video grid scale 1.0)
    private static final float CARD_W = 270f;
    private static final float CARD_H = 148f;
    private static final float SHORTS_W = 125f;
    private static final float SHORTS_H = 208.5f;
    // Channels page: the list of the channels, the divider line and the videos grid after it
    private static final float CHANNEL_X = 9.1f;
    private static final float CHANNEL_W = 241.9f;
    // The skeleton is seen with the sidebar open: there the list ends 10dp before the divider, the videos start 15.5dp after it
    private static final float LIST_TO_DIVIDER = 10f;
    private static final float DIVIDER_TO_GRID = 15.5f;
    private static final float CARD_GAP = 18f; // grid_item_horizontal_spacing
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
    // Real size of the cards, dp
    private final float mCardW;
    private final float mCardH;
    private final float mShortsW;
    private final float mShortsH;
    private final float mChannelW;
    private final float mDividerX;
    private final float mChannelsGridX;

    public SkeletonView(Context context) {
        super(context);
        mDensity = context.getResources().getDisplayMetrics().density;

        // Same size as the cards of the pages (VideoCardPresenter, ShortsCardPresenter)
        float gridScale = MainUIData.instance(context).getVideoGridScale();
        Pair<Integer, Integer> card = GridFragmentHelper.getCardDimensPx(context, R.dimen.card_width, R.dimen.card_height, gridScale);
        Pair<Integer, Integer> shorts = GridFragmentHelper.getCardDimensPx(context, R.dimen.shorts_card_width, R.dimen.shorts_card_height, gridScale);
        mCardW = card.first > 0 ? card.first / mDensity : CARD_W;
        mCardH = card.second > 0 ? card.second / mDensity : CARD_H;
        mShortsW = shorts.first > 0 ? shorts.first / mDensity : SHORTS_W;
        mShortsH = shorts.second > 0 ? shorts.second / mDensity : SHORTS_H;
        // The list of the channels is as wide as its cards (ChannelCardPresenter)
        int channelW = GridFragmentHelper.getChannelCardWidthPx(context, gridScale);
        mChannelW = channelW > 0 ? channelW / mDensity : CHANNEL_W;
        mDividerX = CHANNEL_X + mChannelW + LIST_TO_DIVIDER;
        mChannelsGridX = mDividerX + DIVIDER_TO_GRID;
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
        float rowPitch = mCardH + (316.8f - CARD_H); // the card + the text under it + the row title
        float cardsTop = 121f;

        for (int row = 0; ; row++) {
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

        for (float x = left; x < width; x += mCardW + CARD_GAP) {
            drawCard(canvas, x, top, 157.8f - CARD_H, 193.6f - CARD_H);
        }
    }

    /** Vertical cards: the preview and the title (two lines) + the author */
    private void drawShorts(Canvas canvas) {
        float width = (getWidth() - mContentStart) / mDensity;
        float height = getHeight() / mDensity;

        float k = mShortsW / SHORTS_W; // the text lines are as wide as the card

        for (float top = 105f; top < height; top += mShortsH + (318.5f - SHORTS_H)) {
            for (float x = 0; x < width; x += mShortsW + CARD_GAP) {
                round(canvas, x, top, mShortsW, mShortsH);
                round(canvas, x, top + mShortsH + (222f - SHORTS_H), 112f * k, 18f);
                round(canvas, x, top + mShortsH + (243f - SHORTS_H), 84f * k, 18f);
                round(canvas, x, top + mShortsH + (272f - SHORTS_H), 96f * k, 14f);
            }
        }
    }

    /** Search results: the view is placed inside of the results frame (its top is moved with the page) */
    private void drawSearch(Canvas canvas) {
        float width = getWidth() / mDensity;

        // Header of the row
        round(canvas, 0, 20.5f, 271f, 22f);

        float k = mCardW / CARD_W;

        for (float x = 0; x < width; x += mCardW + CARD_GAP) {
            round(canvas, x, 56f, mCardW, mCardH);
            round(canvas, x, 56f + mCardH + 15f, 250f * k, 20f);
            round(canvas, x, 56f + mCardH + 39f, 180f * k, 20f);
            round(canvas, x, 56f + mCardH + 64f, 100f * k, 13f);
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
                round(canvas, CHANNEL_X, y, mChannelW, 30.5f);
            }

            // Divider
            mPaint.setColor(DIVIDER_COLOR);
            mRect.set(mDividerX * mDensity, 84f * mDensity, (mDividerX + 1f) * mDensity, getHeight());
            canvas.drawRect(mRect, mPaint);
            mPaint.setColor(COLOR);
        }

        // Grid
        float width = (getWidth() - mContentStart) / mDensity;
        for (float top = 105f; top < height; top += mCardH + (246.2f - CARD_H)) {
            for (float x = mChannelsGridX; x < width; x += mCardW + CARD_GAP) {
                drawCard(canvas, x, top, 157.9f - CARD_H, 193.7f - CARD_H);
            }
        }
    }

    /**
     * A video card and two lines of the text under it (the lines are as wide as the card, the gaps don't scale)
     */
    private void drawCard(Canvas canvas, float x, float top, float titleGap, float subtitleGap) {
        float k = mCardW / CARD_W;
        round(canvas, x, top, mCardW, mCardH);
        round(canvas, x, top + mCardH + titleGap, 239.7f * k, BAR_H);
        round(canvas, x, top + mCardH + subtitleGap, 141.3f * k, BAR_H);
    }

    private void round(Canvas canvas, float left, float top, float width, float height) {
        mRect.set(left * mDensity, top * mDensity, (left + width) * mDensity, (top + height) * mDensity);
        canvas.drawRoundRect(mRect, RADIUS * mDensity, RADIUS * mDensity, mPaint);
    }
}
