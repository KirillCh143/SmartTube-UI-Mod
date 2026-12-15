package com.liskovsoft.smartyoutubetv2.tv.presenter;

import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.RowPresenter;
import androidx.recyclerview.widget.RecyclerView.RecycledViewPool;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class CustomListRowPresenter extends ListRowPresenter {
    // Rows share one pool of the cards (RowsSupportFragment). The default (5 per view type) is less than a row,
    // so each row that comes into view inflated its cards again.
    private static final int CARD_POOL_SIZE = 20;
    private static final int CARD_VIEW_TYPES_NUM = 4;

    public CustomListRowPresenter() {
        super(ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED);
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED);
        // The "TV home" look: no plate/shadow under the focused card
        setShadowEnabled(false);
    }

    @Override
    protected void initializeRowViewHolder(RowPresenter.ViewHolder holder) {
        super.initializeRowViewHolder(holder);

        // The pool of the first row becomes the shared one. View types are the indexes of the card presenters (shared mapper).
        RecycledViewPool pool = ((ViewHolder) holder).getGridView().getRecycledViewPool();
        for (int type = 0; type < CARD_VIEW_TYPES_NUM; type++) {
            pool.setMaxRecycledViews(type, CARD_POOL_SIZE);
        }
    }
}
