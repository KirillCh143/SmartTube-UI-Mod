package com.liskovsoft.smartyoutubetv2.common.app.views;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;

public interface ChannelUploadsView {
    void update(VideoGroup videoGroup);
    void showProgressBar(boolean show);
    void clear();
    /**
     * Playlist info above the list. Nulls hide the parts.
     * @param privacy one of PlaylistHeader.PRIVACY_*
     */
    void setHeader(String title, int privacy, String owner, String videoCount);
}
