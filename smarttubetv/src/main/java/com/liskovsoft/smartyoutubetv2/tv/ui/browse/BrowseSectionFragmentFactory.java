package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import androidx.fragment.app.Fragment;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.Row;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.dialog.ErrorDialogFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.RestorableSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.Section;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.VideoSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings.SettingsListFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.MultiVideoGridFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.ShortsGridFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.VideoGridFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.VideoRowsFragment;

import java.util.HashMap;
import java.util.Map;

public class BrowseSectionFragmentFactory extends BrowseSupportFragment.FragmentFactory<Fragment> {
    private static final String TAG = BrowseSectionFragmentFactory.class.getSimpleName();
    private final OnSectionSelectedListener mSectionSelectedListener;
    private Fragment mCurrentFragment;
    private int mFragmentType = BrowseSection.TYPE_GRID;
    private int mSelectedItemIndex = -1;
    private Video mSelectedItem;
    private Runnable mOnSectionSelected;
    // Content of the sections the user left, shown at once on return (see SectionSnapshot)
    private final Map<Integer, SectionSnapshot> mSnapshots = new HashMap<>();
    private int mCurrentSectionId = -1;
    private int mRestoredSectionId = -1;
    private long mRestoredContentMs; // 0: the content of the current page is fresh
    private Host mHost;

    public interface Host {
        /**
         * A page that is still loading is not saved (the previous snapshot of the section is kept)
         */
        boolean isLoading();

        /**
         * The new page shows the saved content
         */
        void onPageRestored();
    }

    public interface OnSectionSelectedListener {
        void onSectionSelected(Row row);
    }

    public BrowseSectionFragmentFactory() {
        this(null);
    }

    public BrowseSectionFragmentFactory(OnSectionSelectedListener sectionSelectedListener) {
        mSectionSelectedListener = sectionSelectedListener;
    }

    /**
     * Called each time when header is changed.<br/>
     * So, no need to clear state.
     */
    @Override
    public Fragment createFragment(Object rowObj) {
        Log.d(TAG, "Creating PageRow fragment");

        Row row = (Row) rowObj;

        HeaderItem header = row.getHeaderItem();

        saveSnapshot(); // the page that is being left

        if (header instanceof SectionHeaderItem) {
            mFragmentType = ((SectionHeaderItem) header).getType();
        }

        Fragment fragment = null;

        switch (mFragmentType) {
            case BrowseSection.TYPE_ROW:
                fragment = new VideoRowsFragment();
                break;
            case BrowseSection.TYPE_GRID:
                fragment = new VideoGridFragment();
                break;
            case BrowseSection.TYPE_SHORTS_GRID:
                fragment = new ShortsGridFragment();
                break;
            case BrowseSection.TYPE_SETTINGS_GRID:
                fragment = new SettingsListFragment();
                break;
            case BrowseSection.TYPE_MULTI_GRID:
                fragment = new MultiVideoGridFragment();
                break;
            case BrowseSection.TYPE_ERROR:
                fragment = new ErrorDialogFragment((ErrorFragmentData) ((SectionHeaderItem) header).getSection().getData());
                break;
        }

        if (fragment != null) {
            mCurrentFragment = fragment;
            mCurrentSectionId = header != null ? (int) header.getId() : -1;

            restoreSnapshot(fragment);

            runListeners(row);

            setCurrentFragmentItemIndex(mSelectedItemIndex);
            selectCurrentFragmentItem(mSelectedItem);

            return fragment;
        }

        throw new IllegalArgumentException(String.format("Invalid row %s", rowObj));
    }

    public void updateCurrentFragment(SettingsGroup group) {
        if (group == null) {
            return;
        }

        if (mCurrentFragment == null) {
            Log.e(TAG, "Page row fragment not initialized for group: " + group.getTitle());
            return;
        }

        if (mCurrentFragment instanceof SettingsSection) {
            ((SettingsSection) mCurrentFragment).update(group);
        } else {
            Log.e(TAG, "updateFragment: Page group fragment has incompatible type: " + mCurrentFragment.getClass().getSimpleName());
        }
    }

    public void updateCurrentFragment(VideoGroup group) {
        if (group == null) {
            return;
        }

        if (group.getAction() == VideoGroup.ACTION_REPLACE) {
            mRestoredContentMs = 0; // the page is reloaded
        }

        if (mCurrentFragment == null) {
            Log.e(TAG, "Page row fragment not initialized for group: " + group.getTitle());
            return;
        }

        updateVideoFragment(mCurrentFragment, group);
    }

    public void clearCurrentFragment() {
        if (mCurrentFragment != null) {
            clearFragment(mCurrentFragment);
        }
    }

    public boolean isEmpty() {
        if (mCurrentFragment instanceof Section) {
            return ((Section) mCurrentFragment).isEmpty();
        }

        return false;
    }

    public Fragment getCurrentFragment() {
        return mCurrentFragment;
    }

    public void setHost(Host host) {
        mHost = host;
    }

    /**
     * True once if the page of the section was filled from the saved content (the caller may refresh it quietly).
     */
    public boolean takeRestoredSection(int sectionId) {
        boolean restored = sectionId != -1 && mRestoredSectionId == sectionId;
        mRestoredSectionId = -1;
        return restored;
    }

    public void clearSnapshots() {
        mSnapshots.clear();
        mRestoredSectionId = -1;
    }

    private void saveSnapshot() {
        if (mCurrentSectionId == -1) {
            return;
        }

        // Don't save a half loaded page. Keep the previous snapshot: e.g. the user left the restored page before its quiet refresh came.
        if (mHost != null && mHost.isLoading()) {
            return;
        }

        SectionSnapshot snapshot = mCurrentFragment instanceof RestorableSection ?
                ((RestorableSection) mCurrentFragment).getSnapshot() : null;

        if (snapshot != null) {
            if (mRestoredContentMs != 0) {
                snapshot.setCreatedMs(mRestoredContentMs);
            }
            mSnapshots.put(mCurrentSectionId, snapshot);
        } else {
            mSnapshots.remove(mCurrentSectionId);
        }
    }

    private void restoreSnapshot(Fragment fragment) {
        mRestoredSectionId = -1;
        mRestoredContentMs = 0;

        SectionSnapshot snapshot = mSnapshots.get(mCurrentSectionId);

        if (snapshot == null) {
            return;
        }

        if (snapshot.isExpired()) {
            mSnapshots.remove(mCurrentSectionId);
            return;
        }

        if (fragment instanceof RestorableSection && ((RestorableSection) fragment).restore(snapshot)) {
            mRestoredSectionId = mCurrentSectionId;
            mRestoredContentMs = snapshot.getCreatedMs();

            Log.d(TAG, "Section %s: the saved content is shown", mCurrentSectionId);

            if (mHost != null) {
                mHost.onPageRestored();
            }
        }
    }

    public void cleanup() {
        Utils.removeCallbacks(mOnSectionSelected);
        mCurrentFragment = null;
        mOnSectionSelected = null;
    }

    public int getCurrentFragmentItemIndex() {
        if (mCurrentFragment instanceof VideoSection) {
            return ((VideoSection) mCurrentFragment).getPosition();
        }

        return -1;
    }

    public void setCurrentFragmentItemIndex(int index) {
        if (index < 0) {
            return;
        }

        mSelectedItemIndex = index;
        mSelectedItem = null;

        if (mCurrentFragment instanceof VideoSection) {
            ((VideoSection) mCurrentFragment).setPosition(index);
            mSelectedItemIndex = -1;
        }
    }

    public void selectCurrentFragmentItem(Video item) {
        if (item == null) {
            return;
        }

        mSelectedItem = item;
        mSelectedItemIndex = -1;

        if (mCurrentFragment instanceof VideoSection) {
            ((VideoSection) mCurrentFragment).selectItem(item);
            mSelectedItem = null;
        }
    }

    private void updateVideoFragment(Fragment fragment, VideoGroup group) {
        if (fragment instanceof VideoSection) {
            ((VideoSection) fragment).update(group);
        } else {
            Log.e(TAG, "updateFragment: Page group fragment has incompatible type: " + fragment.getClass().getSimpleName());
        }
    }

    private void clearFragment(Fragment fragment) {
        if (fragment instanceof Section) {
            ((Section) fragment).clear();
        } else {
            Log.e(TAG, "clearFragment: Page group fragment has incompatible type: " + fragment.getClass().getSimpleName());
        }
    }

    private void runListeners(Row row) {
        Utils.removeCallbacks(mOnSectionSelected);

        // give a chance to clear pending updates
        mOnSectionSelected = () -> {
            if (mSectionSelectedListener != null) {
                mSectionSelectedListener.onSectionSelected(row);
            }
        };

        // Wait till the main fragment changed
        Utils.postDelayed(mOnSectionSelected, 100);
    }
}
