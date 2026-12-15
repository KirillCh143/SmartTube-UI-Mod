package com.liskovsoft.smartyoutubetv2.common.utils;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.youtubeapi.service.internal.PlaybackPrefetch;

/**
 * The link between the video lists and {@link PlaybackPrefetch}: the focused card is prepared in advance, a click on it claims the result.
 */
public final class FocusPlaybackPrefetch {
    private FocusPlaybackPrefetch() {
    }

    /**
     * A card got the focus. Pass null when the focus left the cards (a section, a dialog...): the work is cancelled.
     */
    public static void focus(Video video) {
        if (!PlaybackPrefetch.isEnabled()) {
            return;
        }

        if (!isSuitable(video)) {
            PlaybackPrefetch.focus(null, null);
            return;
        }

        PlaybackPrefetch.focus(video.videoId, video.clickTrackingParams);
    }

    /**
     * The card was clicked: the playback starts.
     */
    public static void claim(Video video) {
        if (video != null) {
            PlaybackPrefetch.claim(video.videoId);
        }
    }

    /**
     * The list screen is paused or gone.
     */
    public static void suspend() {
        PlaybackPrefetch.suspend();
    }

    private static boolean isSuitable(Video video) {
        if (video == null || video.videoId == null || video.isLive || video.isUpcoming || video.isUnplayable || video.isShorts || video.isMovie) {
            return false;
        }

        // Don't disturb the video that is playing now (the playback nonce is shared) and don't waste the traffic in the background
        PlaybackPresenter presenter = PlaybackPresenter.instance(null);

        return !presenter.isRunningInBackground() && !presenter.isPlaying();
    }
}
