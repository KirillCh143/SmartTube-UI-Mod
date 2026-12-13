package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks;

import androidx.leanback.widget.Action;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.PresenterSelector;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions.MoreAction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Splits all the secondary actions of the player into the groups of the controls row:<br/>
 * LEFT: channel, description, subscribe<br/>
 * MAIN (right): like, dislike, chat, zoom, add to playlist<br/>
 * TAIL (right): subtitles, advanced settings (or the three dots if there are other buttons)<br/>
 * EXTRA (right): is shown instead of MAIN and TAIL when the three dots are pressed.
 */
class ControlsClusters {
    static final int EXTRA_ROWS = 3;
    static final int EXTRA_ROW_SIZE = 8;
    private static final int[] LEFT_IDS = {R.id.action_channel, R.id.action_info, R.id.action_subscribe};
    private static final int[] MAIN_IDS = {R.id.action_thumbs_up, R.id.action_thumbs_down, R.id.action_chat,
            R.id.action_video_zoom, R.id.action_playlist_add};
    // Subtitles and advanced settings are the last in the group
    private static final int[] TAIL_IDS = {R.id.lb_control_closed_captioning, R.id.lb_control_high_quality};

    private final ObjectAdapter mSource;
    private final Action mMoreAction;
    private final ClusterAdapter mLeft = new ClusterAdapter(Part.LEFT);
    private final ClusterAdapter mMain = new ClusterAdapter(Part.MAIN);
    private final ClusterAdapter mTail = new ClusterAdapter(Part.TAIL);
    // The additional buttons: EXTRA_ROWS rows of EXTRA_ROW_SIZE buttons
    private final ClusterAdapter[] mExtra = new ClusterAdapter[EXTRA_ROWS];
    private final ObjectAdapter.DataObserver mObserver = new ObjectAdapter.DataObserver() {
        @Override
        public void onChanged() {
            rebuild(true);
        }

        @Override
        public void onItemRangeChanged(int positionStart, int itemCount) {
            // Icon or state of the action is changed
            for (int i = 0; i < itemCount; i++) {
                Object item = mSource.get(positionStart + i);
                mLeft.notifyChanged(item);
                mMain.notifyChanged(item);
                mTail.notifyChanged(item);
                for (ClusterAdapter row : mExtra) {
                    row.notifyChanged(item);
                }
            }
        }

        @Override
        public void onItemRangeInserted(int positionStart, int itemCount) {
            rebuild(true);
        }

        @Override
        public void onItemRangeRemoved(int positionStart, int itemCount) {
            rebuild(true);
        }
    };

    private boolean mIsExtraShown;
    private boolean mHasExtra;

    private enum Part {LEFT, MAIN, TAIL, EXTRA}

    ControlsClusters(ObjectAdapter source, Action moreAction) {
        mSource = source;
        mMoreAction = moreAction;

        for (int i = 0; i < EXTRA_ROWS; i++) {
            mExtra[i] = new ClusterAdapter(Part.EXTRA);
        }

        if (mSource != null) {
            mSource.registerObserver(mObserver);
        }

        rebuild(false);
    }

    void release() {
        if (mSource != null) {
            mSource.unregisterObserver(mObserver);
        }
    }

    ObjectAdapter getLeft() {
        return mLeft;
    }

    ObjectAdapter getMain() {
        return mMain;
    }

    ObjectAdapter getTail() {
        return mTail;
    }

    ObjectAdapter getExtra(int row) {
        return mExtra[row];
    }

    boolean isExtraShown() {
        return mIsExtraShown;
    }

    void setExtraShown(boolean shown) {
        if (mIsExtraShown == shown) {
            return;
        }

        mIsExtraShown = shown;
        rebuild(true);
    }

    private void rebuild(boolean notify) {
        List<Object> all = new ArrayList<>();

        if (mSource != null) {
            for (int i = 0; i < mSource.size(); i++) {
                all.add(mSource.get(i));
            }
        }

        // Other buttons: everything that has no own place
        List<Object> others = new ArrayList<>();
        for (Object item : all) {
            if (!isIn(item, LEFT_IDS) && !isIn(item, MAIN_IDS) && !isIn(item, TAIL_IDS)) {
                others.add(item);
            }
        }
        mHasExtra = !others.isEmpty();

        List<Object> left = pick(all, LEFT_IDS);
        List<Object> main = mIsExtraShown ? new ArrayList<>() : pick(all, MAIN_IDS);
        List<Object> tail = new ArrayList<>();
        List<Object> extra = new ArrayList<>();

        if (mIsExtraShown) {
            // Advanced settings go first, then the other buttons, the last one closes the list
            extra.addAll(pick(all, new int[]{R.id.lb_control_high_quality}));
            extra.addAll(others);
        } else {
            tail.addAll(pick(all, new int[]{R.id.lb_control_closed_captioning}));

            if (mHasExtra) {
                tail.add(mMoreAction);
            } else {
                tail.addAll(pick(all, new int[]{R.id.lb_control_high_quality}));
            }
        }

        mLeft.set(left, notify);
        mMain.set(main, notify);
        mTail.set(tail, notify);
        // Rows of EXTRA_ROW_SIZE buttons, the rest is moved to the next row.
        // The three dots are always at the end of the first row: the same place as in the usual controls.
        if (mIsExtraShown) {
            int first = Math.min(EXTRA_ROW_SIZE - 1, extra.size());
            List<Object> row0 = new ArrayList<>(extra.subList(0, first));
            row0.add(mMoreAction);
            mExtra[0].set(row0, notify);

            for (int row = 1; row < EXTRA_ROWS; row++) {
                int from = Math.min(first + (row - 1) * EXTRA_ROW_SIZE, extra.size());
                int to = Math.min(from + EXTRA_ROW_SIZE, extra.size());
                mExtra[row].set(new ArrayList<>(extra.subList(from, to)), notify);
            }
        } else {
            for (ClusterAdapter row : mExtra) {
                row.set(new ArrayList<>(), notify);
            }
        }
    }

    private static List<Object> pick(List<Object> all, int[] ids) {
        List<Object> result = new ArrayList<>();

        for (int id : ids) {
            for (Object item : all) {
                if (item instanceof Action && ((Action) item).getId() == id) {
                    result.add(item);
                }
            }
        }

        return result;
    }

    private static boolean isIn(Object item, int[] ids) {
        if (!(item instanceof Action)) {
            return false;
        }

        long id = ((Action) item).getId();

        for (int i : ids) {
            if (i == id) {
                return true;
            }
        }

        return false;
    }

    private static class ClusterAdapter extends ObjectAdapter {
        private final Part mPart;
        private List<Object> mItems = new ArrayList<>();

        ClusterAdapter(Part part) {
            super(new PresenterSelector() {
                @Override
                public Presenter getPresenter(Object item) {
                    // The presenter is provided by the control bar
                    return null;
                }
            });
            mPart = part;
        }

        void set(List<Object> items, boolean notify) {
            boolean same = mItems.equals(items);
            mItems = items;

            if (notify && !same) {
                notifyChanged();
            }
        }

        void notifyChanged(Object item) {
            int index = mItems.indexOf(item);

            if (index != -1) {
                notifyItemRangeChanged(index, 1);
            }
        }

        @Override
        public int size() {
            return mItems.size();
        }

        @Override
        public Object get(int position) {
            return mItems.get(position);
        }
    }
}
