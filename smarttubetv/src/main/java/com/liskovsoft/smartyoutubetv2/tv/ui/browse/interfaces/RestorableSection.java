package com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces;

import com.liskovsoft.smartyoutubetv2.tv.ui.browse.SectionSnapshot;

/**
 * A section page whose content can be saved when the user leaves it and shown at once when the user comes back.
 */
public interface RestorableSection {
    /**
     * @return a copy of the content or null when there is nothing to save
     */
    SectionSnapshot getSnapshot();

    /**
     * Shows the saved content (right away or once the page is created).
     * @return false when the snapshot doesn't fit this page
     */
    boolean restore(SectionSnapshot snapshot);
}
