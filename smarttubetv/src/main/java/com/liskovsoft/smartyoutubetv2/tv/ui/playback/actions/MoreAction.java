package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Action;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * The three dots button. Switches the right part of the player controls to the additional buttons and back.
 */
public class MoreAction extends Action {
    public MoreAction(Context context) {
        super(R.id.action_more);

        setIcon(ActionHelpers.toBitmapDrawable(context, ContextCompat.getDrawable(context, R.drawable.action_more)));
        setLabel1(context.getString(R.string.action_more));
    }
}
