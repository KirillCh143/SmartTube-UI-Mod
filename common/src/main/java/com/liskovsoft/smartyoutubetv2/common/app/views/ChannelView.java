package com.liskovsoft.smartyoutubetv2.common.app.views;

import com.liskovsoft.mediaserviceinterfaces.data.ChannelHeader;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;

public interface ChannelView {
    void update(VideoGroup videoGroup);
    void setPosition(int index);
    void showProgressBar(boolean show);
    void clear();
    /**
     * Banner, avatar, description. Null header: the loading is over, but there's no data.
     */
    void setChannelHeader(ChannelHeader header, boolean isSubscribed);
    void setSubscribed(boolean isSubscribed);
}
