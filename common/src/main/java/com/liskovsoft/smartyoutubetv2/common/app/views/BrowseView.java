package com.liskovsoft.smartyoutubetv2.common.app.views;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;

public interface BrowseView {
    int RESTORED_NONE = 0;
    int RESTORED_FULL = 1;
    /**
     * The user left the section before its first load was over
     */
    int RESTORED_PARTIAL = 2;
    void addSection(int index, BrowseSection section);
    void removeSection(BrowseSection category);
    void removeAllSections();
    void selectSection(int index, boolean focusOnContent);
    void updateSection(VideoGroup group);
    void updateSection(SettingsGroup group);
    void clearSection(BrowseSection section);
    /**
     * Once after the section is shown: whether its page shows the content saved when the user left it (it's not reloaded).
     * @return {@link #RESTORED_NONE}, {@link #RESTORED_FULL} or {@link #RESTORED_PARTIAL}
     */
    int takeRestoredSection(int sectionId);
    /**
     * The page of the current section has a row with this title
     */
    boolean hasSectionRow(String title);
    int getSectionRowsNum();
    /**
     * Drop the saved content of the sections (it's out of date).
     */
    void clearSectionCache();
    void clearSectionCache(int sectionId);
    void selectSectionItem(int index);
    void selectSectionItem(Video item);
    void showError(ErrorFragmentData data);
    void showProgressBar(boolean show);
    boolean isProgressBarShowing();
    void focusOnContent();
    boolean isEmpty();
    void updateBadge();
}
