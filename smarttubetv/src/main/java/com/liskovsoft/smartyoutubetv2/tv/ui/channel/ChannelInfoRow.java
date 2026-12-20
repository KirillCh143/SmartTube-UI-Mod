package com.liskovsoft.smartyoutubetv2.tv.ui.channel;

import androidx.leanback.widget.Row;

import com.liskovsoft.mediaserviceinterfaces.data.ChannelHeader;

/**
 * The first row of the channel page: banner, avatar, title, description, Subscribe.
 */
public class ChannelInfoRow extends Row {
    public interface Callback {
        void onSubscribeClicked();
        void onAboutClicked();
    }

    private final Callback mCallback;
    private ChannelHeader mHeader;
    private String mFallbackTitle;
    private boolean mIsLoaded;
    private boolean mIsSubscribed;
    private Runnable mOnChanged;

    public ChannelInfoRow(Callback callback) {
        mCallback = callback;
    }

    public Callback getCallback() {
        return mCallback;
    }

    /**
     * Header is null when it couldn't be loaded
     */
    public void setHeader(ChannelHeader header, boolean isSubscribed) {
        mHeader = header;
        mIsSubscribed = isSubscribed;
        mIsLoaded = true;
        notifyChanged();
    }

    public void setSubscribed(boolean isSubscribed) {
        mIsSubscribed = isSubscribed;
        notifyChanged();
    }

    /**
     * Title shown while the header is loading or when there's no header
     */
    public void setFallbackTitle(String title) {
        mFallbackTitle = title;
        notifyChanged();
    }

    /**
     * New channel: forget the old data
     */
    public void reset() {
        mHeader = null;
        mFallbackTitle = null;
        mIsLoaded = false;
        mIsSubscribed = false;
        notifyChanged();
    }

    public ChannelHeader getHeader() {
        return mHeader;
    }

    public String getFallbackTitle() {
        return mFallbackTitle;
    }

    public boolean isLoaded() {
        return mIsLoaded;
    }

    public boolean isSubscribed() {
        return mIsSubscribed;
    }

    /**
     * The bound view is updated in place (rebinding through the adapter would recreate it and lose the focus)
     */
    void setOnChanged(Runnable onChanged) {
        mOnChanged = onChanged;
    }

    Runnable getOnChanged() {
        return mOnChanged;
    }

    private void notifyChanged() {
        if (mOnChanged != null) {
            mOnChanged.run();
        }
    }
}
