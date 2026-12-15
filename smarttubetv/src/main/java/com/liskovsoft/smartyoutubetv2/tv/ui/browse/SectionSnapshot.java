package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The content of a section page (rows or a grid) at the moment the user left it.<br/>
 * Keeps the same {@link Video} and {@link VideoGroup} objects: a video points to its group,
 * the group holds the next page key, so the restored page continues to load more on scroll.
 */
public final class SectionSnapshot {
    private final boolean mIsRows;
    private final List<Row> mRows;
    private boolean mIsPartial;

    public static final class Row {
        public final int id;
        public final String title;
        public final List<Video> videos;
        public final List<VideoGroup> groups;

        public Row(int id, String title, List<Video> videos, List<VideoGroup> groups) {
            this.id = id;
            this.title = title;
            // Copies: the page that owns the lists may change or clear them later
            this.videos = new ArrayList<>(videos);
            this.groups = new ArrayList<>(groups);
        }

        public boolean isShorts() {
            return !groups.isEmpty() && groups.get(0).isShorts();
        }
    }

    public SectionSnapshot(boolean isRows, List<Row> rows) {
        mIsRows = isRows;
        mRows = Collections.unmodifiableList(new ArrayList<>(rows));
    }

    public boolean isRows() {
        return mIsRows;
    }

    public List<Row> getRows() {
        return mRows;
    }

    /**
     * The first load of the page wasn't over when the user left it
     */
    public boolean isPartial() {
        return mIsPartial;
    }

    void setPartial(boolean partial) {
        mIsPartial = partial;
    }

}
