package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build.VERSION;
import android.util.LruCache;
import android.util.Pair;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.leanback.widget.Presenter;
import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.complexcardview.ComplexImageCardView;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/*
 * A CardPresenter is used to generate Views and bind Objects to them on demand.
 * It contains an Image CardView
 */
public class VideoCardPresenter extends LongClickPresenter {
    private static final String TAG = VideoCardPresenter.class.getSimpleName();
    /**
     * Stack color by the thumbnail url, so a card that comes back into view doesn't analyze its image again
     */
    private static final LruCache<String, Integer> sStackColors = new LruCache<>(500);
    /**
     * Stack color of a thumbnail without a distinct hue (and before the thumbnail is loaded)
     */
    private static final int STACK_COLOR_GRAY = Color.rgb(140, 140, 140);
    private int mDefaultBackgroundColor = -1;
    private int mDefaultTextColor = -1;
    private int mSelectedBackgroundColor = -1;
    private int mSelectedTextColor = -1;
    private int mDefaultSubtitleColor = -1;
    private int mSelectedSubtitleColor = -1;
    private int mCardPreviewType;
    private int mThumbQuality;
    private int mWidth;
    private int mHeight;
    private boolean mIsFixedHeight;
    private int mTitleLinesNum;
    private int mContentLinesNum;
    /**
     * Height of a card with the max number of text lines (for the card width {@link #mFixedHeightWidth})
     */
    private int mFixedHeight;
    private int mFixedHeightWidth;

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        Context context = parent.getContext();

        mDefaultBackgroundColor =
            ContextCompat.getColor(context, Helpers.getThemeAttr(context, R.attr.cardDefaultBackground));
        mDefaultTextColor =
                ContextCompat.getColor(context, R.color.card_title_unselected);
        mSelectedBackgroundColor =
                ContextCompat.getColor(context, Helpers.getThemeAttr(context, R.attr.cardSelectedBackground));
        mSelectedTextColor =
                ContextCompat.getColor(context, R.color.card_title_selected);
        mDefaultSubtitleColor =
                ContextCompat.getColor(context, R.color.card_subtitle_unselected);
        mSelectedSubtitleColor =
                ContextCompat.getColor(context, R.color.card_subtitle_selected);

        mCardPreviewType = getCardPreviewType(context);
        mThumbQuality = getThumbQuality(context);

        boolean isCardMultilineTitleEnabled = isCardMultilineTitleEnabled(context);
        boolean isCardMultilineSubtitleEnabled = isCardMultilineSubtitleEnabled(context);
        boolean isCardTextAutoScrollEnabled = isCardTextAutoScrollEnabled(context);
        float cardTextScrollSpeed = getCardTextScrollSpeed(context);

        updateDimensions(context);

        FocusCardView cardView = new FocusCardView(context);

        mTitleLinesNum = isCardMultilineTitleEnabled ? 2 : 1;
        mContentLinesNum = isCardMultilineSubtitleEnabled ? 2 : 1;
        cardView.setTitleLinesNum(mTitleLinesNum);
        cardView.setContentLinesNum(mContentLinesNum);
        cardView.enableTextAutoScroll(isCardTextAutoScrollEnabled);
        cardView.setTextScrollSpeed(cardTextScrollSpeed);
        cardView.setFocusable(true);
        cardView.setFocusableInTouchMode(true);
        cardView.enableBadge(isBadgeEnabled());
        cardView.enableTitle(isTitleEnabled());
        cardView.enableContent(isContentEnabled());
        // MOD: no plate under the text of the card (it's seen over the video in the player)
        cardView.setBackgroundColor(Color.TRANSPARENT);
        if (VERSION.SDK_INT >= 23) {
            // No press highlight (gray plate under the thumbnail when OK is pressed)
            cardView.setForeground(null);
        }
        //if (VERSION.SDK_INT >= 23 && MainUIData.instance(context).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)) {
        //    cardView.setForeground(ContextCompat.getDrawable(context, R.drawable.lb_card_outline));
        //}
        applyCardTextStyle(cardView);
        cardView.initViews();
        updateCardBackgroundColor(cardView, false);
        return new ViewHolder(cardView);
    }

    /**
     * The card keeps its views and the focus frame, so a focus change only sets colors (no lookups, no drawable inflation).
     */
    private final class FocusCardView extends ComplexImageCardView {
        private View mImageWrapper;
        private TextView mTitleText;
        private TextView mContentText;
        private Drawable mFocusOutline;
        private boolean mIsInitialized;

        FocusCardView(Context context) {
            super(context);
        }

        void initViews() {
            mImageWrapper = findViewById(R.id.main_image_wrapper);
            mTitleText = findViewById(R.id.title_text);
            mContentText = findViewById(R.id.content_text);
            if (VERSION.SDK_INT >= 23) {
                mFocusOutline = ContextCompat.getDrawable(getContext(), R.drawable.card_focus_outline);
            }

            // The text sits right on the dark background
            View infoField = findViewById(R.id.info_field);
            if (infoField != null) {
                infoField.setBackgroundColor(Color.TRANSPARENT);
                infoField.setPadding(0, infoField.getPaddingTop(), 0, 0);
            }

            mIsInitialized = true;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);

            if (!mIsFixedHeight || !mIsInitialized) {
                return;
            }

            int width = getMeasuredWidth();

            if (mFixedHeight <= 0 || mFixedHeightWidth != width) {
                mFixedHeight = measureMaxHeight(widthMeasureSpec, heightMeasureSpec);
                mFixedHeightWidth = width;
            }

            if (getMeasuredHeight() < mFixedHeight) {
                // The text stays right under the thumbnail, the free space goes below it
                setMeasuredDimension(width, mFixedHeight);
            }
        }

        /**
         * Height of the card when the title and the subtitle take all their lines.
         */
        private int measureMaxHeight(int widthMeasureSpec, int heightMeasureSpec) {
            if (mTitleText != null) {
                mTitleText.setMinLines(mTitleLinesNum);
            }
            if (mContentText != null) {
                mContentText.setMinLines(mContentLinesNum);
            }

            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            int maxHeight = getMeasuredHeight();

            if (mTitleText != null) {
                mTitleText.setMinLines(0);
            }
            if (mContentText != null) {
                mContentText.setMinLines(0);
            }

            super.onMeasure(widthMeasureSpec, heightMeasureSpec);

            return maxHeight;
        }

        @Override
        public void setSelected(boolean selected) {
            if (mIsInitialized) { // the super constructor may call it
                updateCardBackgroundColor(this, selected);
            }
            super.setSelected(selected);
        }
    }

    /**
     * "TV home" look: the text sits right on the dark background (no card plate), bigger title, dimmed subtitle.
     */
    private void applyCardTextStyle(ComplexImageCardView view) {
        Context context = view.getContext();

        TextView titleText = view.findViewById(R.id.title_text);
        if (titleText != null) {
            titleText.setTextSize(TypedValue.COMPLEX_UNIT_PX, context.getResources().getDimension(R.dimen.lb_basic_card_title_text_size));
            titleText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        TextView contentText = view.findViewById(R.id.content_text);
        if (contentText != null) {
            contentText.setTextSize(TypedValue.COMPLEX_UNIT_PX, context.getResources().getDimension(R.dimen.lb_basic_card_content_text_size));
            contentText.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
    }

    private void updateCardBackgroundColor(FocusCardView view, boolean selected) {
        // White rounded frame around the thumbnail of the focused card
        if (view.mImageWrapper != null && VERSION.SDK_INT >= 23) {
            view.mImageWrapper.setForeground(selected ? view.mFocusOutline : null);
        }

        // Both background colors should be set because the view's
        // background is temporarily visible during animations.
        // NOTE: has visual bug with rounded corners
        //view.setBackgroundColor(backgroundColor);

        if (view.mTitleText != null) {
            view.mTitleText.setTextColor(selected ? mSelectedTextColor : mDefaultTextColor);
        }
        if (view.mContentText != null) {
            view.mContentText.setTextColor(selected ? mSelectedSubtitleColor : mDefaultSubtitleColor);
        }
    }

    @Override
    public void onBindViewHolder(Presenter.ViewHolder viewHolder, Object item) {
        super.onBindViewHolder(viewHolder, item);

        Video video = (Video) item;

        ComplexImageCardView cardView = (ComplexImageCardView) viewHolder.view;
        Context context = cardView.getContext();

        cardView.setTitleText(video.getTitle());
        cardView.setContentText(video.getSecondTitle());
        // Count progress that very close to zero. E.g. when user closed video immediately.
        cardView.setProgress(video.percentWatched > 0 && video.percentWatched < 1 ? 1 : Math.round(video.percentWatched));
        cardView.setBadgeText(
                video.hasNewContent ? context.getString(R.string.badge_new_content) :
                video.isLive ? context.getString(R.string.badge_live) :
                video.isShorts ? context.getString(R.string.header_shorts).toUpperCase() :
                video.badge
        );
        cardView.setBadgeColor(video.hasNewContent || video.isLive || video.isUpcoming ?
                ContextCompat.getColor(context, R.color.dark_red) : ContextCompat.getColor(context, R.color.black));

        boolean isPlaylist = isStackEnabled() && isPlaylistCard(video);
        cardView.enableStack(isPlaylist);
        cardView.setBadgeIcon(isPlaylist && video.badge != null && !video.hasNewContent ? R.drawable.ic_badge_playlist : 0);

        if (mCardPreviewType != MainUIData.CARD_PREVIEW_DISABLED) {
            cardView.setPreview(video);
            cardView.setMute(mCardPreviewType == MainUIData.CARD_PREVIEW_MUTED);
        }

        cardView.setMainImageDimensions(mWidth, mHeight);

        if (context instanceof Activity && ((Activity) context).isDestroyed()) {
            // Glide.with(context): IllegalArgumentException: You cannot start a load for a destroyed activity
            return;
        }

        RequestListener<Drawable> listener = mErrorListener;

        if (isPlaylist) {
            String thumbUrl = ClickbaitRemover.updateThumbnail(video, mThumbQuality);
            Integer stackColor = thumbUrl != null ? sStackColors.get(thumbUrl) : null;
            cardView.setStackColor(stackColor != null ? stackColor : STACK_COLOR_GRAY);
            if (stackColor == null) {
                listener = new StackColorListener(cardView);
            }
        }

        thumbnailRequest(context, video)
                .listener(listener)
                .error(
                    // Updated thumbnail url not found
                    Glide.with(context)
                        .load(video.cardImageUrl) // always working
                        //.placeholder(mDefaultCardImage)
                        .apply(ViewUtil.glideCachedOptions())
                        .listener(listener)
                        .error(R.drawable.card_placeholder) // R.color.lb_grey
                )
                .into(cardView.getMainImageView());
    }

    /**
     * Grids: all cards have the height of a card with the max number of text lines,
     * so the cards of a grid row stay on one line (the grid places every column on its own).
     */
    public void setFixedHeight(boolean fixedHeight) {
        mIsFixedHeight = fixedHeight;
    }

    /**
     * Loads the thumbnail of a card that is about to come into view, so it's shown at once (from the memory cache).
     */
    public void preload(Context context, Video video) {
        if (mWidth <= 0 || mHeight <= 0 || video == null || (context instanceof Activity && ((Activity) context).isDestroyed())) {
            return;
        }

        thumbnailRequest(context, video).preload(mWidth, mHeight);
    }

    /**
     * Same request for the card and for the preload: the memory cache key must match.
     */
    private RequestBuilder<Drawable> thumbnailRequest(Context context, Video video) {
        return Glide.with(context)
                //.asBitmap() // disable animation (webp, gif)
                .load(ClickbaitRemover.updateThumbnail(video, mThumbQuality))
                //.placeholder(mDefaultCardImage)
                .apply(ViewUtil.glideCachedOptions())
                // improve image compression on low end devices
                .override(mWidth, mHeight)
                // Set explicitly (into(ImageView) adds it for the centerCrop scale type), so the preload has the same key
                .optionalCenterCrop();
    }

    @Override
    public void onUnbindViewHolder(Presenter.ViewHolder viewHolder) {
        super.onUnbindViewHolder(viewHolder);

        ComplexImageCardView cardView = (ComplexImageCardView) viewHolder.view;

        // Remove references to images so that the garbage collector can free up memory.
        cardView.setBadgeImage(null);
        cardView.setMainImage(null);

        // Cleanup Glide resources. https://chatgpt.com/share/682120c5-e428-8010-b848-371b2dec0cd5
        Glide.with(cardView.getContext().getApplicationContext()).clear(cardView.getMainImageView());
    }

    private void updateDimensions(Context context) {
        Pair<Integer, Integer> dimens = getCardDimensPx(context);

        mWidth = dimens.first;
        mHeight = dimens.second;
    }
    
    protected Pair<Integer, Integer> getCardDimensPx(Context context) {
        return GridFragmentHelper.getCardDimensPx(context, R.dimen.card_width, R.dimen.card_height, MainUIData.instance(context).getVideoGridScale());
    }

    protected boolean isCardTextAutoScrollEnabled(Context context) {
        // The "TV home" look: long titles of the focused card are not scrolled (they are ellipsized)
        return false;
    }

    protected int getCardPreviewType(Context context) {
        return MainUIData.instance(context).getCardPreviewType();
    }

    protected boolean isCardMultilineTitleEnabled(Context context) {
        return MainUIData.instance(context).isCardMultilineTitleEnabled();
    }

    protected boolean isCardMultilineSubtitleEnabled(Context context) {
        return MainUIData.instance(context).isCardMultilineSubtitleEnabled();
    }

    protected float getCardTextScrollSpeed(Context context) {
        return MainUIData.instance(context).getCardTextScrollSpeed();
    }

    protected int getThumbQuality(Context context) {
        return MainUIData.instance(context).getThumbQuality();
    }

    protected boolean isContentEnabled() {
        return true;
    }

    protected boolean isTitleEnabled() {
        return true;
    }

    protected boolean isBadgeEnabled() {
        return true;
    }

    /**
     * Playlist cards are drawn as a stack of cards
     */
    protected boolean isStackEnabled() {
        return true;
    }

    /**
     * Playlists and mixes (but not upcoming videos, which also have no duration and have a text badge)
     */
    private static boolean isPlaylistCard(Video video) {
        return !video.isShorts && !video.isUpcoming && (video.isPlaylistAsChannel() || (video.isMix() && !video.isChannel()));
    }

    /**
     * The stack color comes from the thumbnail: its main hue, muted to the same lightness for all cards (like on YouTube web).
     */
    private static int calculateStackColor(Bitmap bitmap) {
        Bitmap small = null;

        try {
            Bitmap source = bitmap;

            if (VERSION.SDK_INT >= 26 && bitmap.getConfig() == Bitmap.Config.HARDWARE) {
                // Pixels of a hardware bitmap can't be read directly
                source = bitmap.copy(Bitmap.Config.ARGB_8888, false);
            }

            if (source == null) {
                return STACK_COLOR_GRAY;
            }

            small = Bitmap.createScaledBitmap(source, 24, 14, true);

            if (source != bitmap && source != small) {
                source.recycle();
            }
        } catch (RuntimeException e) {
            Log.e(TAG, "Can't read the thumbnail: " + e);
            return STACK_COLOR_GRAY;
        }

        // The average of the hues weighted by how colorful the pixel is
        float[] hsv = new float[3];
        double x = 0;
        double y = 0;
        int count = 0;

        for (int row = 0; row < small.getHeight(); row++) {
            for (int col = 0; col < small.getWidth(); col++) {
                Color.colorToHSV(small.getPixel(col, row), hsv);
                double weight = hsv[1] * hsv[2];
                double angle = Math.toRadians(hsv[0]);
                x += Math.cos(angle) * weight;
                y += Math.sin(angle) * weight;
                count++;
            }
        }

        if (small != bitmap) {
            small.recycle();
        }

        if (count == 0 || Math.hypot(x, y) / count < 0.08) {
            return STACK_COLOR_GRAY;
        }

        float hue = (float) Math.toDegrees(Math.atan2(y, x));

        if (hue < 0) {
            hue += 360;
        }

        return ColorUtils.HSLToColor(new float[] {hue, 0.12f, 0.52f});
    }

    /**
     * Calculates the stack color once the thumbnail is loaded.<br/>
     * Glide cancels the previous request of a recycled card, so the color always belongs to the bound video.
     */
    private static final class StackColorListener implements RequestListener<Drawable> {
        private final ComplexImageCardView mCardView;

        StackColorListener(ComplexImageCardView cardView) {
            mCardView = cardView;
        }

        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
            Log.e(TAG, "Glide load failed: " + e);
            return false;
        }

        @Override
        public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
            if (resource instanceof BitmapDrawable && ((BitmapDrawable) resource).getBitmap() != null) {
                int color = calculateStackColor(((BitmapDrawable) resource).getBitmap());
                if (model instanceof String) {
                    sStackColors.put((String) model, color);
                }
                mCardView.setStackColor(color);
            }
            return false;
        }
    }

    private final RequestListener<Drawable> mErrorListener = new RequestListener<Drawable>() {
        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
            Log.e(TAG, "Glide load failed: " + e);
            return false;
        }

        @Override
        public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
            return false;
        }
    };

    private final RequestListener<Bitmap> mErrorListener2 = new RequestListener<Bitmap>() {
        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Bitmap> target, boolean isFirstResource) {
            Log.e(TAG, "Glide load failed: " + e);
            return false;
        }

        @Override
        public boolean onResourceReady(Bitmap resource, Object model, Target<Bitmap> target, DataSource dataSource, boolean isFirstResource) {
            return false;
        }
    };
}
