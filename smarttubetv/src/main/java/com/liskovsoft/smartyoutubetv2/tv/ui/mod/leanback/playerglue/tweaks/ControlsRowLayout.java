package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks;

import android.content.Context;
import android.graphics.Rect;
import android.view.FocusFinder;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RelativeLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Row with all the player buttons (left, center and right groups). <br/>
 * Gives the focus to the button that was focused last (or to the center one at the first time).
 */
public class ControlsRowLayout extends RelativeLayout {
    private View mLastFocused;

    public ControlsRowLayout(Context context) {
        super(context);
    }

    public ControlsRowLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public ControlsRowLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        mLastFocused = focused;
    }

    @Override
    public View focusSearch(View focused, int direction) {
        // The additional buttons are in several rows: move between them
        if (focused != null && (direction == FOCUS_UP || direction == FOCUS_DOWN)) {
            View next = FocusFinder.getInstance().findNextFocus(this, focused, direction);

            if (next != null) {
                return next;
            }
        }

        return super.focusSearch(focused, direction);
    }

    public void setLastFocused(View view) {
        mLastFocused = view;
    }

    public void resetFocus() {
        mLastFocused = null;
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        View target = mLastFocused;

        if (target == null || !target.isShown() || !target.isFocusable() || !isDescendant(target)) {
            target = findDefaultFocus();
        }

        if (target != null && target.requestFocus()) {
            return true;
        }

        return super.onRequestFocusInDescendants(direction, previouslyFocusedRect);
    }

    private View findDefaultFocus() {
        ViewGroup center = findViewById(R.id.controls_dock);

        if (center instanceof ViewGroup) {
            // The first child of the dock is the control bar
            View bar = center.getChildCount() > 0 ? center.getChildAt(0) : null;

            if (bar instanceof ViewGroup && ((ViewGroup) bar).getChildCount() > 0) {
                ViewGroup group = (ViewGroup) bar;
                return group.getChildAt(group.getChildCount() / 2);
            }
        }

        return null;
    }

    private boolean isDescendant(View view) {
        View parent = view;

        while (parent != null) {
            if (parent == this) {
                return true;
            }
            parent = parent.getParent() instanceof View ? (View) parent.getParent() : null;
        }

        return false;
    }
}
