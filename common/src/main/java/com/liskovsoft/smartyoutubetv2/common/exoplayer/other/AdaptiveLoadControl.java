package com.liskovsoft.smartyoutubetv2.common.exoplayer.other;

import android.os.SystemClock;

import com.google.android.exoplayer2.LoadControl;
import com.google.android.exoplayer2.Renderer;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.trackselection.TrackSelectionArray;
import com.google.android.exoplayer2.upstream.Allocator;
import com.google.android.exoplayer2.util.Util;
import com.liskovsoft.sharedutils.mylogger.Log;

/**
 * MOD: the start buffer adapts to how fast the buffer grows.<br/>
 * The player starts with the usual buffer (2.5 s) or sooner: with {@link #FAST_START_MS} buffered, when the media is loaded
 * at least {@link #FAST_START_RATE} times faster than it plays (measured over {@link #RATE_WINDOW_MS} at least).
 * Then the loading is far ahead of the playback and a stall at the start is unlikely. A slow network or a heavy quality
 * (4K on a slow link) keeps the usual buffer. The network and the quality are measured together, no bitrate is needed.<br/>
 * A rebuffering (a stall while playing) keeps the usual rule (5 s).
 */
public class AdaptiveLoadControl implements LoadControl {
    private static final String TAG = AdaptiveLoadControl.class.getSimpleName();
    private static final long FAST_START_MS = 500;
    private static final float FAST_START_RATE = 2.0f;
    private static final long RATE_WINDOW_MS = 300;
    // The player asks every 10 ms while buffering: a longer gap means another buffering (a new video, a seek)
    private static final long SESSION_GAP_MS = 500;
    private final LoadControl mDelegate;
    private long mLastCallMs;
    private long mFirstDataMs = -1;
    private long mFirstDataBufferedMs;

    public AdaptiveLoadControl(LoadControl delegate) {
        mDelegate = delegate;
    }

    @Override
    public boolean shouldStartPlayback(long bufferedDurationUs, float playbackSpeed, boolean rebuffering) {
        if (mDelegate.shouldStartPlayback(bufferedDurationUs, playbackSpeed, rebuffering)) {
            return true; // the usual buffer is ready
        }

        if (rebuffering) {
            return false; // a stall while playing: the usual rule only
        }

        long nowMs = SystemClock.elapsedRealtime();

        if (nowMs - mLastCallMs > SESSION_GAP_MS) {
            mFirstDataMs = -1; // another buffering
        }

        mLastCallMs = nowMs;

        long bufferedMs = Util.getPlayoutDurationForMediaDuration(bufferedDurationUs, playbackSpeed) / 1_000;

        if (bufferedMs <= 0) {
            mFirstDataMs = -1;
            return false;
        }

        if (mFirstDataMs == -1) {
            // The first data may come in a burst: the rate is measured from here on
            mFirstDataMs = nowMs;
            mFirstDataBufferedMs = bufferedMs;
            return false;
        }

        long elapsedMs = nowMs - mFirstDataMs;

        if (bufferedMs < FAST_START_MS || elapsedMs < RATE_WINDOW_MS) {
            return false;
        }

        float rate = (bufferedMs - mFirstDataBufferedMs) / (float) elapsedMs;

        if (rate >= FAST_START_RATE) {
            Log.d(TAG, "Fast start: %s ms buffered, loading %.1fx faster than playing", bufferedMs, rate);
            mFirstDataMs = -1;
            return true;
        }

        return false;
    }

    @Override
    public void onPrepared() {
        mFirstDataMs = -1;
        mDelegate.onPrepared();
    }

    @Override
    public void onTracksSelected(Renderer[] renderers, TrackGroupArray trackGroups, TrackSelectionArray trackSelections) {
        mDelegate.onTracksSelected(renderers, trackGroups, trackSelections);
    }

    @Override
    public void onStopped() {
        mFirstDataMs = -1;
        mDelegate.onStopped();
    }

    @Override
    public void onReleased() {
        mFirstDataMs = -1;
        mDelegate.onReleased();
    }

    @Override
    public Allocator getAllocator() {
        return mDelegate.getAllocator();
    }

    @Override
    public long getBackBufferDurationUs() {
        return mDelegate.getBackBufferDurationUs();
    }

    @Override
    public boolean retainBackBufferFromKeyframe() {
        return mDelegate.retainBackBufferFromKeyframe();
    }

    @Override
    public boolean shouldContinueLoading(long bufferedDurationUs, float playbackSpeed) {
        return mDelegate.shouldContinueLoading(bufferedDurationUs, playbackSpeed);
    }
}
