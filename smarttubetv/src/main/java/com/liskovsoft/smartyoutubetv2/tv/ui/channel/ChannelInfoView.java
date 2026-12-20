package com.liskovsoft.smartyoutubetv2.tv.ui.channel;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * The channel info row. The focus that comes into the row (page start, Up from the videos) goes to Subscribe.
 */
public class ChannelInfoView extends LinearLayout {
    public ChannelInfoView(Context context) {
        super(context);
    }

    public ChannelInfoView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public ChannelInfoView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        View subscribe = findViewById(R.id.channel_subscribe);

        if (subscribe != null && subscribe.getVisibility() == View.VISIBLE && subscribe.requestFocus()) {
            return true;
        }

        return super.onRequestFocusInDescendants(direction, previouslyFocusedRect);
    }
}
