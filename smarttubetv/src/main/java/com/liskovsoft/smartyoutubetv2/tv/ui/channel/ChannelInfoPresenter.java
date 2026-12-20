package com.liskovsoft.smartyoutubetv2.tv.ui.channel;

import android.content.Context;
import android.graphics.Outline;
import android.os.Build.VERSION;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.leanback.widget.RowPresenter;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.liskovsoft.mediaserviceinterfaces.data.ChannelHeader;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * The first row of the channel page (see channel_info_row.xml)
 */
public class ChannelInfoPresenter extends RowPresenter {
    public ChannelInfoPresenter() {
        setHeaderPresenter(null);
        setSelectEffectEnabled(false);
    }

    @Override
    protected ViewHolder createRowViewHolder(ViewGroup parent) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.channel_info_row, parent, false);

        ImageView banner = view.findViewById(R.id.channel_banner);
        if (VERSION.SDK_INT >= 21) {
            float radius = view.getResources().getDimension(R.dimen.channel_banner_radius);
            banner.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            banner.setClipToOutline(true);
        }

        return new ViewHolder(view);
    }

    @Override
    protected void onBindRowViewHolder(ViewHolder vh, Object item) {
        super.onBindRowViewHolder(vh, item);

        ChannelInfoRow row = (ChannelInfoRow) item;
        View view = vh.view;

        view.findViewById(R.id.channel_subscribe).setOnClickListener(v -> row.getCallback().onSubscribeClicked());
        view.findViewById(R.id.channel_about).setOnClickListener(v -> row.getCallback().onAboutClicked());

        row.setOnChanged(new Runnable() {
            private String mBannerUrl;
            private String mAvatarUrl;
            private boolean mIsBannerSet;

            @Override
            public void run() {
                bind(view, row);
            }

            private void bind(View view, ChannelInfoRow row) {
                Context context = view.getContext();
                ChannelHeader header = row.getHeader();

                TextView title = view.findViewById(R.id.channel_title);
                TextView subtitle = view.findViewById(R.id.channel_subtitle);
                TextView description = view.findViewById(R.id.channel_description);
                TextView subscribe = view.findViewById(R.id.channel_subscribe);
                ImageView avatar = view.findViewById(R.id.channel_avatar);
                ImageView banner = view.findViewById(R.id.channel_banner);

                String titleText = header != null && header.getTitle() != null ? header.getTitle() : row.getFallbackTitle();
                setText(title, titleText);
                setText(subtitle, header != null ? header.getSubtitle() : null);
                setText(description, header != null ? header.getDescription() : null);

                String subscribeText = header != null ? (row.isSubscribed() ? header.getSubscribedText() : header.getSubscribeText()) : null;
                if (subscribeText == null) {
                    subscribeText = context.getString(row.isSubscribed() ? R.string.subscribed_to_channel : R.string.action_subscribe);
                }
                subscribe.setText(subscribeText);

                // About: when there is something to show
                boolean hasAbout = header != null && (header.getFullDescription() != null || header.getMoreInfo() != null);
                View about = view.findViewById(R.id.channel_about);
                boolean wasHidden = about.getVisibility() != View.VISIBLE;
                about.setVisibility(hasAbout ? View.VISIBLE : View.GONE);

                // The page starts with the focus on About: it appears with the loaded header, Subscribe had the focus till then
                if (hasAbout && wasHidden && subscribe.isFocused()) {
                    about.requestFocus();
                }

                String avatarUrl = header != null ? header.getAvatarUrl() : null;
                if (!Helpers.equals(avatarUrl, mAvatarUrl)) {
                    mAvatarUrl = avatarUrl;
                    if (avatarUrl != null) {
                        Glide.with(context)
                                .load(avatarUrl)
                                .apply(ViewUtil.glideCachedOptions())
                                .apply(RequestOptions.circleCropTransform())
                                .into(avatar);
                    } else {
                        Glide.with(context).clear(avatar);
                    }
                }
                avatar.setVisibility(avatarUrl != null ? View.VISIBLE : View.GONE);

                if (!row.isLoaded()) {
                    // Loading: the empty plate
                    if (mIsBannerSet || mBannerUrl != null) {
                        Glide.with(context).clear(banner);
                        banner.setImageDrawable(null);
                    }
                    mBannerUrl = null;
                    mIsBannerSet = false;
                    return;
                }

                String bannerUrl = header != null ? header.getBannerUrl() : null;

                if (mIsBannerSet && Helpers.equals(bannerUrl, mBannerUrl)) {
                    return;
                }

                mIsBannerSet = true;
                mBannerUrl = bannerUrl;

                if (bannerUrl != null) {
                    Glide.with(context)
                            .load(bannerUrl)
                            .apply(ViewUtil.glideCachedOptions())
                            .transform(new ChannelBannerTransformation())
                            .error(R.drawable.channel_banner_placeholder)
                            .into(banner);
                } else {
                    Glide.with(context).clear(banner);
                    banner.setImageResource(R.drawable.channel_banner_placeholder);
                }
            }
        });

        row.getOnChanged().run();
    }

    @Override
    protected void onUnbindRowViewHolder(ViewHolder vh) {
        Object item = vh.getRow();

        if (item instanceof ChannelInfoRow) {
            ((ChannelInfoRow) item).setOnChanged(null);
        }

        View view = vh.view;
        Glide.with(view.getContext()).clear((View) view.findViewById(R.id.channel_banner));
        Glide.with(view.getContext()).clear((View) view.findViewById(R.id.channel_avatar));

        super.onUnbindRowViewHolder(vh);
    }

    private static void setText(TextView view, String text) {
        view.setText(text);
        view.setVisibility(text != null && !text.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
