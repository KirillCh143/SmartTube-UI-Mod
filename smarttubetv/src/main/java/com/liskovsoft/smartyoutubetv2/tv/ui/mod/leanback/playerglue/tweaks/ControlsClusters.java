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
import java.util.Set;

/**
 * Splits all the secondary actions of the player into the groups of the controls row:<br/>
 * LEFT: channel, description, subscribe<br/>
 * MAIN (right): the buttons of the main menu from the settings (up to 7)<br/>
 * TAIL (right): the three dots (only if the hidden menu has buttons), its own pill in both states<br/>
 * EXTRA (right): the buttons of the hidden menu, are shown instead of MAIN and TAIL when the three dots are pressed
 * (the other groups are hidden then, see PlaybackTransportRowPresenter).
 */
class ControlsClusters {
    // The additional buttons are in one row (up to 15 buttons), it takes the whole width of the controls
    static final int EXTRA_ROWS = 1;
    private static final int[] LEFT_IDS = {R.id.action_channel, R.id.action_info, R.id.action_subscribe};

    private final ObjectAdapter mSource;
    // Ids of the buttons of the main menu (the order is the order of the source)
    private final Set<Long> mMainIds;
    private final Action mMoreAction;
    private final ClusterAdapter mLeft = new ClusterAdapter(Part.LEFT);
    private final ClusterAdapter mMain = new ClusterAdapter(Part.MAIN);
    private final ClusterAdapter mTail = new ClusterAdapter(Part.TAIL);
    // The additional buttons (one row)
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

    ControlsClusters(ObjectAdapter source, Action moreAction, Set<Long> mainIds) {
        mSource = source;
        mMoreAction = moreAction;
        mMainIds = mainIds;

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

        List<Object> left = pick(all, LEFT_IDS);
        List<Object> mainAll = new ArrayList<>();
        // Other buttons (the hidden menu): everything that has no own place
        List<Object> others = new ArrayList<>();
        for (Object item : all) {
            if (isIn(item, LEFT_IDS)) {
                continue;
            }

            if (item instanceof Action && mMainIds.contains(((Action) item).getId())) {
                mainAll.add(item);
            } else {
                others.add(item);
            }
        }
        mHasExtra = !others.isEmpty();

        if (!mHasExtra) {
            mIsExtraShown = false;
        }

        List<Object> main = mIsExtraShown ? new ArrayList<>() : mainAll;
        List<Object> extra = mIsExtraShown ? others : new ArrayList<>();
        // The three dots stay in place (and keep the focus) when the additional buttons are shown
        List<Object> tail = new ArrayList<>();

        if (mHasExtra) {
            tail.add(mMoreAction);
        }

        mLeft.set(left, notify);
        mMain.set(main, notify);
        mTail.set(tail, notify);
        mExtra[0].set(extra, notify);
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
