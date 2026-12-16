package com.liskovsoft.smartyoutubetv2.tv.ui.playback.other;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.HashSet;
import java.util.Set;

/**
 * MOD: the player buttons from the settings and the ids of their actions
 */
public final class PlayerButtonActions {
    private static final int[][] BUTTON_ACTIONS = {
            {PlayerTweaksData.PLAYER_BUTTON_LIKE, R.id.action_thumbs_up},
            {PlayerTweaksData.PLAYER_BUTTON_DISLIKE, R.id.action_thumbs_down},
            {PlayerTweaksData.PLAYER_BUTTON_CHAT, R.id.action_chat},
            {PlayerTweaksData.PLAYER_BUTTON_VIDEO_ZOOM, R.id.action_video_zoom},
            {PlayerTweaksData.PLAYER_BUTTON_ADD_TO_PLAYLIST, R.id.action_playlist_add},
            {PlayerTweaksData.PLAYER_BUTTON_SUBTITLES, R.id.lb_control_closed_captioning},
            {PlayerTweaksData.PLAYER_BUTTON_HIGH_QUALITY, R.id.lb_control_high_quality},
            {PlayerTweaksData.PLAYER_BUTTON_REPEAT_MODE, R.id.action_repeat},
            {PlayerTweaksData.PLAYER_BUTTON_VIDEO_SPEED, R.id.action_video_speed},
            {PlayerTweaksData.PLAYER_BUTTON_PIP, R.id.action_pip},
            {PlayerTweaksData.PLAYER_BUTTON_SCREEN_DIMMING, R.id.action_screen_dimming},
            {PlayerTweaksData.PLAYER_BUTTON_SEARCH, R.id.action_search},
            {PlayerTweaksData.PLAYER_BUTTON_SHARE, R.id.action_share},
            {PlayerTweaksData.PLAYER_BUTTON_SEEK_INTERVAL, R.id.action_seek_interval},
            {PlayerTweaksData.PLAYER_BUTTON_VIDEO_ROTATE, R.id.action_rotate},
            {PlayerTweaksData.PLAYER_BUTTON_VIDEO_FLIP, R.id.action_flip},
            {PlayerTweaksData.PLAYER_BUTTON_SOUND_OFF, R.id.action_sound_off},
            {PlayerTweaksData.PLAYER_BUTTON_AFR, R.id.action_afr},
            {PlayerTweaksData.PLAYER_BUTTON_PLAYBACK_QUEUE, R.id.action_playback_queue},
            {PlayerTweaksData.PLAYER_BUTTON_CONTENT_BLOCK, R.id.action_content_block},
            {PlayerTweaksData.PLAYER_BUTTON_VIDEO_STATS, R.id.action_video_stats}
    };

    private PlayerButtonActions() {
    }

    /**
     * @return id of the action or -1
     */
    public static int getActionId(int button) {
        for (int[] pair : BUTTON_ACTIONS) {
            if (pair[0] == button) {
                return pair[1];
            }
        }

        return -1;
    }

    /**
     * Ids of the actions on the right of the playback buttons (the rest of the buttons are behind the three dots)
     */
    public static Set<Long> getMainActionIds(Context context) {
        Set<Long> result = new HashSet<>();

        for (int button : PlayerTweaksData.instance(context).getMainPlayerButtons()) {
            int id = getActionId(button);

            if (id != -1) {
                result.add((long) id);
            }
        }

        return result;
    }
}
