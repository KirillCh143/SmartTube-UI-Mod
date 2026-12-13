package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

/**
 * An action that has a counter shown under the button when it is focused (likes, dislikes).
 */
public interface CountAction {
    CharSequence getCount();
    void setCount(CharSequence count);
}
