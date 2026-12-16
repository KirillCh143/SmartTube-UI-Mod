package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.app.Activity;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.complexcardview.ComplexImageView;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Playlist page: a video of the list, the thumbnail on the left and the text on the right.
 */
public class PlaylistVideoCardPresenter extends LongClickPresenter {
    private int mThumbWidth;
    private int mThumbHeight;
    private int mThumbQuality;

    private static final class VideoViewHolder extends ViewHolder {
        private final ComplexImageView mImageWrapper;
        private final ImageView mImage;
        private final TextView mTitle;
        private final TextView mSubtitle;

        VideoViewHolder(View view) {
            super(view);
            mImageWrapper = view.findViewById(R.id.playlist_item_image);
            mImage = mImageWrapper.findViewById(R.id.main_image);
            mTitle = view.findViewById(R.id.playlist_item_title);
            mSubtitle = view.findViewById(R.id.playlist_item_subtitle);
        }
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        Context context = parent.getContext();

        mThumbWidth = context.getResources().getDimensionPixelSize(R.dimen.playlist_item_thumb_width);
        mThumbHeight = context.getResources().getDimensionPixelSize(R.dimen.playlist_item_thumb_height);
        mThumbQuality = MainUIData.instance(context).getThumbQuality();

        View view = LayoutInflater.from(context).inflate(R.layout.playlist_video_item, parent, false);

        // Exact width: the item may be wrapped into a wrap_content container
        int listWidth = context.getResources().getDisplayMetrics().widthPixels
                - context.getResources().getDimensionPixelSize(R.dimen.playlist_list_start)
                - context.getResources().getDimensionPixelSize(R.dimen.playlist_list_end);
        view.setLayoutParams(new ViewGroup.LayoutParams(listWidth, ViewGroup.LayoutParams.WRAP_CONTENT));
        VideoViewHolder holder = new VideoViewHolder(view);

        // The image fills the thumbnail frame (it's wrap_content inside the card's image wrapper)
        holder.mImage.setLayoutParams(new RelativeLayout.LayoutParams(mThumbWidth, mThumbHeight));
        holder.mImageWrapper.setMainImageDimensions(mThumbWidth, mThumbHeight);

        return holder;
    }

    @Override
    public void onBindViewHolder(ViewHolder viewHolder, Object item) {
        super.onBindViewHolder(viewHolder, item);

        VideoViewHolder holder = (VideoViewHolder) viewHolder;
        Video video = (Video) item;
        Context context = holder.view.getContext();

        holder.mTitle.setText(video.getTitle());
        holder.mSubtitle.setText(video.getSecondTitle());
        holder.mSubtitle.setVisibility(video.getSecondTitle() != null ? View.VISIBLE : View.GONE);

        holder.mImageWrapper.setProgress(video.percentWatched > 0 && video.percentWatched < 1 ? 1 : Math.round(video.percentWatched));
        holder.mImageWrapper.setBadgeText(video.isLive ? context.getString(R.string.badge_live) : video.badge);
        holder.mImageWrapper.setBadgeColor(ContextCompat.getColor(context, video.isLive || video.isUpcoming ? R.color.dark_red : R.color.black));

        if (context instanceof Activity && ((Activity) context).isDestroyed()) {
            return;
        }

        Glide.with(context)
                .load(ClickbaitRemover.updateThumbnail(video, mThumbQuality))
                .apply(ViewUtil.glideCachedOptions())
                .override(mThumbWidth, mThumbHeight)
                .optionalCenterCrop()
                .error(
                        Glide.with(context)
                                .load(video.cardImageUrl)
                                .apply(ViewUtil.glideCachedOptions())
                                .error(R.drawable.card_placeholder)
                )
                .into(holder.mImage);
    }

    @Override
    public void onUnbindViewHolder(ViewHolder viewHolder) {
        super.onUnbindViewHolder(viewHolder);

        VideoViewHolder holder = (VideoViewHolder) viewHolder;
        holder.mImage.setImageDrawable(null);
        Glide.with(holder.view.getContext().getApplicationContext()).clear(holder.mImage);
    }
}
