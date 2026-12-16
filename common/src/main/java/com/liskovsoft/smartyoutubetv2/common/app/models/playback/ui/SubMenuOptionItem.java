package com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;

/**
 * MOD: an item that opens a nested list of options (one more level of the settings).<br/>
 * The settings page shows the nested list in place. The usual dialog opens it as a new dialog.
 */
public class SubMenuOptionItem implements OptionItem {
    public interface CategoryBuilder {
        /**
         * The list is built every time it's opened (it may depend on the other settings)
         */
        OptionCategory build();
    }

    public interface ValueProvider {
        CharSequence getValue();
    }

    private final Context mContext;
    private final CharSequence mTitle;
    private final CategoryBuilder mBuilder;
    private final ValueProvider mValueProvider;

    public SubMenuOptionItem(Context context, CharSequence title, CategoryBuilder builder, ValueProvider valueProvider) {
        mContext = context;
        mTitle = title;
        mBuilder = builder;
        mValueProvider = valueProvider;
    }

    public OptionCategory buildCategory() {
        return mBuilder.build();
    }

    /**
     * Short text on the right of the item (e.g. the number of the selected options)
     */
    public CharSequence getValue() {
        return mValueProvider != null ? mValueProvider.getValue() : null;
    }

    @Override
    public int getId() {
        return 0;
    }

    @Override
    public CharSequence getTitle() {
        return mTitle;
    }

    @Override
    public CharSequence getDescription() {
        return null;
    }

    @Override
    public boolean isSelected() {
        return false;
    }

    /**
     * The usual dialog: open the nested list as a new dialog
     */
    @Override
    public void onSelect(boolean isSelected) {
        OptionCategory category = buildCategory();

        if (category == null) {
            return;
        }

        AppDialogPresenter dialog = AppDialogPresenter.instance(mContext);
        dialog.appendCategory(category);
        dialog.showDialog(category.title);
    }

    @Override
    public Object getData() {
        return null;
    }

    @Override
    public void setRequired(OptionItem... items) {
    }

    @Override
    public OptionItem[] getRequired() {
        return null;
    }

    @Override
    public void setRadio(OptionItem... items) {
    }

    @Override
    public OptionItem[] getRadio() {
        return null;
    }

    @Override
    public ChatReceiver getChatReceiver() {
        return null;
    }

    @Override
    public CommentsReceiver getCommentsReceiver() {
        return null;
    }
}
