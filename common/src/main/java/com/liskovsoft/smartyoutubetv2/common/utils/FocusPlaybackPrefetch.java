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
     * MOD: a focused suggestion under the player, while a video is playing (the focus option):
     * the playing video keeps the playback nonce of its own fetch (see FormatInfoWrapper), so the fetch doesn't disturb it.
     */
    public static void prefetch(Video video) {
        if (PlaybackPrefetch.isEnabled() && isSuitableInPlayer(video)) {
            PlaybackPrefetch.focus(video.videoId, video.clickTrackingParams);
        }
    }

    /**
     * MOD: the next video of the playing one (Next, the autoplay). The caller checks its option.
     */
    public static void prefetchNext(Video video) {
        if (isSuitableInPlayer(video)) {
            PlaybackPrefetch.prefetch(video.videoId, video.clickTrackingParams);
        }
    }

    private static boolean isSuitableInPlayer(Video video) {
        // Don't waste the traffic in the background
        return isSuitableVideo(video) && !PlaybackPresenter.instance(null).isRunningInBackground();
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

    private static boolean isSuitableVideo(Video video) {
        return video != null && video.videoId != null && !video.isLive && !video.isUpcoming && !video.isUnplayable && !video.isShorts && !video.isMovie;
    }

    private static boolean isSuitable(Video video) {
        if (!isSuitableVideo(video)) {
            return false;
        }

        // Don't disturb the video that is playing now (the playback nonce is shared) and don't waste the traffic in the background
        PlaybackPresenter presenter = PlaybackPresenter.instance(null);

        return !presenter.isRunningInBackground() && !presenter.isPlaying();
    }
}
