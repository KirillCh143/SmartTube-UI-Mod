package com.liskovsoft.smartyoutubetv2.tv.ui.browse.settings;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.VerticalGridView;
import android.widget.ImageView;
import androidx.core.content.ContextCompat;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SubMenuOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Settings page: list of settings on the left, sub items of the focused setting on the right.<br/>
 * Sub items become active (focusable) after the setting is clicked.
 */
public class SettingsListFragment extends Fragment implements SettingsSection,
        BrowseSupportFragment.MainFragmentAdapterProvider {
    private final BrowseSupportFragment.MainFragmentAdapter<Fragment> mMainFragmentAdapter =
            new BrowseSupportFragment.MainFragmentAdapter<>(this);
    private final ArrayObjectAdapter mAdapter = new ArrayObjectAdapter(new ItemPresenter());
    private final ArrayObjectAdapter mPanelAdapter = new ArrayObjectAdapter(new PanelItemPresenter());
    private final List<SettingsGroup> mPendingUpdates = new ArrayList<>();
    private VerticalGridView mList;
    private VerticalGridView mPanelList;
    private VerticalGridView mSubList;
    private View mPanelContainer;
    private View mDivider;
    private final ArrayObjectAdapter mSubAdapter = new ArrayObjectAdapter(new SubItemPresenter());
    private final java.util.Map<OptionCategory, OptionItem> mRadioOverride = new java.util.HashMap<>();
    private OptionCategory mSubCategory;
    // Nested sub lists (see SubMenuOptionItem): the parent lists and the items that opened the nested ones
    private final Deque<OptionCategory> mSubStack = new ArrayDeque<>();
    private final Deque<SubMenuOptionItem> mSubParents = new ArrayDeque<>();
    private boolean mSubOpen;
    private int mSubDescendantFocusability;
    private SettingsItem mFocusedItem;
    private View mFocusedView;
    private boolean mPanelActive;
    // Dialogs requested by loadPanel() that have not arrived yet (each one must be captured, otherwise it opens for real)
    private int mPendingCaptures;
    private final android.os.Handler mHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable mDisarmRunnable = () -> {
        mPendingCaptures = 0;
        AppDialogPresenter.setCaptureListener(null);
    };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyDataReady(getMainFragmentAdapter());
        }
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.settings_page, container, false);

        mList = root.findViewById(R.id.settings_list);
        mPanelList = root.findViewById(R.id.settings_panel_list);
        mSubList = root.findViewById(R.id.settings_sub_list);
        mPanelContainer = root.findViewById(R.id.settings_panel_container);
        mDivider = root.findViewById(R.id.settings_divider);

        mList.setAdapter(new ItemBridgeAdapter(mAdapter));
        mPanelList.setAdapter(new ItemBridgeAdapter(mPanelAdapter));
        mSubList.setAdapter(new ItemBridgeAdapter(mSubAdapter));

        // The page frame keeps the full screen width but is shifted by the sidebar.
        // So keep the right panel inside the visible area.
        root.getViewTreeObserver().addOnPreDrawListener(() -> {
            updatePanelEndMargin();
            return true;
        });
        setPanelActive(false);

        // Apply updates that came before the view was ready
        for (SettingsGroup group : mPendingUpdates) {
            update(group);
        }
        mPendingUpdates.clear();

        if (getMainFragmentAdapter().getFragmentHost() != null) {
            getMainFragmentAdapter().getFragmentHost().notifyViewCreated(getMainFragmentAdapter());
        }

        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        // Settings could be changed in a dialog
        if (mFocusedItem != null) {
            loadPanel(mFocusedItem);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        disarmCapture();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        disarmCapture();
        mList = null;
        mPanelList = null;
        mSubList = null;
        mPanelContainer = null;
        mDivider = null;
        mSubOpen = false;
        mFocusedView = null;
    }

    @Override
    public BrowseSupportFragment.MainFragmentAdapter<Fragment> getMainFragmentAdapter() {
        return mMainFragmentAdapter;
    }

    @Override
    public void update(SettingsGroup group) {
        if (mList == null) {
            mPendingUpdates.add(group);
            return;
        }

        mAdapter.clear();

        if (group != null) {
            for (SettingsItem item : group.getItems()) {
                mAdapter.add(item);
            }
        }

        if (mAdapter.size() > 0) {
            loadPanel((SettingsItem) mAdapter.get(0));
        }

        updateDivider();
    }

    @Override
    public void clear() {
        mAdapter.clear();
        updateDivider();
    }

    /**
     * The divider line goes with the list: before the content comes it would be seen alone.<br/>
     * The items of the list fade in (item animator), so does the line.
     */
    private void updateDivider() {
        if (mDivider == null) {
            return;
        }

        boolean show = mAdapter.size() > 0;

        if (show && mDivider.getVisibility() != View.VISIBLE) {
            long duration = mList != null && mList.getItemAnimator() != null ? mList.getItemAnimator().getAddDuration() : 0;
            mDivider.setAlpha(0);
            mDivider.setVisibility(View.VISIBLE);
            mDivider.animate().alpha(1).setDuration(duration).start();
        } else if (!show) {
            mDivider.animate().cancel();
            mDivider.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    public boolean isEmpty() {
        return mAdapter.size() == 0 && mPendingUpdates.isEmpty();
    }

    /**
     * Collect the content of the settings dialog without showing it.<br/>
     * Some presenters build the dialog asynchronously, so the capture stays armed for a while.
     */
    private void loadPanel(SettingsItem item) {
        mFocusedItem = item;
        markSelectedItem();

        resetSub();
        mRadioOverride.clear();

        if (mPanelList == null) {
            return;
        }

        mPanelAdapter.clear();

        // Don't expose settings content if the password is set
        if (item == null || GeneralData.instance(getContext()).getSettingsPassword() != null) {
            return;
        }

        // The panel may be loaded several times in a row (page update, resume, fast scroll of the sidebar).
        // Keep the capture armed until every requested dialog has arrived,
        // otherwise the late one is shown as a real dialog on the right.
        mPendingCaptures++;

        AppDialogPresenter.setCaptureListener((title, categories) -> {
            mPendingCaptures = Math.max(0, mPendingCaptures - 1);
            boolean latest = mPendingCaptures == 0;

            if (latest) {
                disarmCapture();
            }

            // Only the result of the last request is shown
            if (!latest || mPanelList == null || categories == null) {
                return;
            }

            mPanelAdapter.clear();

            for (OptionCategory category : categories) {
                if (category.options != null && !category.options.isEmpty()) {
                    mPanelAdapter.add(category);
                }
            }
        });

        mHandler.removeCallbacks(mDisarmRunnable);
        mHandler.postDelayed(mDisarmRunnable, 3000);

        try {
            item.onClick.run();
        } catch (Exception e) {
            mPendingCaptures = Math.max(0, mPendingCaptures - 1);
            if (mPendingCaptures == 0) {
                disarmCapture();
            }
        }
    }

    /**
     * Keep the selected setting highlighted while the focus is in its sub items
     */
    private void markSelectedItem() {
        if (mList == null) {
            return;
        }

        for (int i = 0; i < mList.getChildCount(); i++) {
            View child = mList.getChildAt(i);
            child.setActivated(child.getTag() != null && child.getTag() == mFocusedItem);
        }
    }

    private void disarmCapture() {
        mPendingCaptures = 0;
        mHandler.removeCallbacks(mDisarmRunnable);
        AppDialogPresenter.setCaptureListener(null);
    }

    private void updatePanelEndMargin() {
        if (mPanelContainer == null || mPanelContainer.getParent() == null) {
            return;
        }

        View page = (View) mPanelContainer.getParent();
        View frame = page.getParent() instanceof View ? (View) page.getParent() : null;

        if (frame == null || !(frame.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) {
            return;
        }

        int shift = ((ViewGroup.MarginLayoutParams) frame.getLayoutParams()).getMarginStart();
        int margin = shift + getResources().getDimensionPixelSize(R.dimen.settings_panel_end_gap);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) mPanelContainer.getLayoutParams();

        if (params.getMarginEnd() != margin) {
            params.setMarginEnd(margin);
            mPanelContainer.setLayoutParams(params);
        }
    }

    private void setPanelActive(boolean active) {
        mPanelActive = active;

        if (mPanelList == null) {
            return;
        }

        mPanelList.setFocusable(active);
        mPanelList.setFocusableInTouchMode(active);
        // Update already bound rows right now (rebind happens later)
        for (int i = 0; i < mPanelList.getChildCount(); i++) {
            View child = mPanelList.getChildAt(i);
            child.setFocusable(active);
            child.setFocusableInTouchMode(active);
        }
        mPanelAdapter.notifyArrayItemRangeChanged(0, mPanelAdapter.size());
    }

    private void activatePanel() {
        if (mPanelAdapter.size() == 0) {
            return;
        }

        setPanelActive(true);
        mPanelList.post(() -> {
            if (mPanelList != null) {
                mPanelList.setSelectedPosition(0);
                View first = mPanelList.getChildAt(0);
                if (first != null) {
                    first.requestFocus();
                } else {
                    mPanelList.requestFocus();
                }
            }
        });
    }

    private void deactivatePanel() {
        if (mSubOpen) {
            closeSub(null);
            return;
        }

        setPanelActive(false);

        if (mFocusedView != null) {
            mFocusedView.requestFocus();
        }
    }

    private void onItemClicked(SettingsItem item) {
        disarmCapture();
        String password = GeneralData.instance(getContext()).getSettingsPassword();

        if (password == null) {
            if (mPanelAdapter.size() > 0 && item == mFocusedItem) {
                activatePanel();
            } else {
                item.onClick.run();
            }
        } else {
            SimpleEditDialog.showPassword(
                    getContext(),
                    getContext().getString(R.string.enter_settings_password),
                    null,
                    newValue -> {
                        if (Utils.passwordMatch(password, newValue)) {
                            item.onClick.run();
                            return true;
                        }
                        return false;
                    });
        }
    }

    private void onPanelItemClicked(OptionCategory category) {
        disarmCapture();
        OptionItem first = category.options.get(0);

        switch (category.type) {
            case OptionCategory.TYPE_SINGLE_SWITCH:
                first.onSelect(!first.isSelected());
                mPanelAdapter.notifyArrayItemRangeChanged(0, mPanelAdapter.size());
                break;
            case OptionCategory.TYPE_SINGLE_BUTTON:
                first.onSelect(true);
                break;
            case OptionCategory.TYPE_RADIO_LIST:
            case OptionCategory.TYPE_CHECKBOX_LIST:
                openSub(category);
                break;
            case OptionCategory.TYPE_STRING_LIST:
                if (hasSubMenus(category)) {
                    openSub(category);
                    break;
                }
                // fall through
            default:
                AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
                dialog.appendCategory(category);
                dialog.showDialog(category.title);
                break;
        }
    }

    private long slideDuration() {
        return 250;
    }

    private int slideWidth() {
        int w = mPanelContainer != null ? mPanelContainer.getWidth() : 0;
        return w > 0 ? w : getResources().getDisplayMetrics().widthPixels;
    }

    /**
     * Current sub items slide under the settings list, new ones come from the right.
     */
    private void openSub(OptionCategory category) {
        if (mSubOpen || mSubList == null) {
            return;
        }

        mSubStack.clear();
        mSubParents.clear();
        int selected = fillSub(category);

        mSubOpen = true;
        mSubDescendantFocusability = mPanelList.getDescendantFocusability();
        mPanelList.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);

        final int width = slideWidth();
        mSubList.setTranslationX(width);
        mSubList.setVisibility(View.VISIBLE);
        mSubList.animate().translationX(0).setDuration(slideDuration()).setListener(null).start();
        mPanelList.animate().translationX(-width).setDuration(slideDuration()).start();

        focusSub(selected);
    }

    /**
     * @return position of the selected radio item
     */
    private int fillSub(OptionCategory category) {
        mSubCategory = category;
        mSubAdapter.clear();
        int selected = 0;
        for (int i = 0; i < category.options.size(); i++) {
            OptionItem option = category.options.get(i);
            mSubAdapter.add(option);
            if (category.type == OptionCategory.TYPE_RADIO_LIST && isRadioSelected(category, option)) {
                selected = i;
            }
        }

        return selected;
    }

    private void focusSub(int position) {
        mSubList.post(() -> {
            if (mSubList == null) {
                return;
            }
            mSubList.setSelectedPosition(position);
            View row = mSubList.getChildAt(Math.max(0, position - mSubList.getChildAdapterPosition(mSubList.getChildAt(0))));
            if (row != null) {
                row.requestFocus();
            } else {
                mSubList.requestFocus();
            }
        });
    }

    private static boolean hasSubMenus(OptionCategory category) {
        if (category.options == null) {
            return false;
        }

        for (OptionItem option : category.options) {
            if (option instanceof SubMenuOptionItem) {
                return true;
            }
        }

        return false;
    }

    /**
     * Opens the nested list in place of the current sub items (new ones come from the right)
     */
    private void pushSub(SubMenuOptionItem item) {
        OptionCategory category = item.buildCategory();

        if (category == null || category.options == null || category.options.isEmpty() || mSubList == null) {
            return;
        }

        mSubStack.push(mSubCategory);
        mSubParents.push(item);
        int selected = fillSub(category);

        mSubList.setTranslationX(slideWidth() / 4f);
        mSubList.animate().translationX(0).setDuration(slideDuration()).setListener(null).start();

        focusSub(selected);
    }

    /**
     * Back from the nested list to its parent
     */
    private void popSub() {
        if (mSubStack.isEmpty() || mSubList == null) {
            closeSub(null);
            return;
        }

        OptionCategory parent = mSubStack.pop();
        SubMenuOptionItem item = mSubParents.pop();
        fillSub(parent);

        mSubList.setTranslationX(-slideWidth() / 4f);
        mSubList.animate().translationX(0).setDuration(slideDuration()).setListener(null).start();

        focusSub(Math.max(0, parent.options.indexOf(item)));
    }

    private void closeSub(Runnable onClosed) {
        if (!mSubOpen || mSubList == null) {
            return;
        }

        mSubOpen = false;
        mSubStack.clear();
        mSubParents.clear();

        final int width = slideWidth();
        mPanelList.animate().translationX(0).setDuration(slideDuration()).start();
        mSubList.animate().translationX(width).setDuration(slideDuration())
                .setListener(new android.animation.AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(android.animation.Animator animation) {
                        if (mSubList != null && !mSubOpen) {
                            mSubList.setVisibility(View.INVISIBLE);
                        }
                    }
                }).start();

        mPanelList.setDescendantFocusability(mSubDescendantFocusability);

        // Return focus to the row that was opened
        int index = -1;
        for (int i = 0; i < mPanelAdapter.size(); i++) {
            if (mPanelAdapter.get(i) == mSubCategory) {
                index = i;
                break;
            }
        }

        final int position = Math.max(0, index);
        mPanelList.setSelectedPosition(position);
        mPanelList.post(() -> {
            if (mPanelList == null) {
                return;
            }
            View row = mPanelList.findViewHolderForAdapterPosition(position) != null ?
                    mPanelList.findViewHolderForAdapterPosition(position).itemView : null;
            if (row != null) {
                row.requestFocus();
            }
        });

        if (onClosed != null) {
            onClosed.run();
        }
    }

    private void resetSub() {
        if (mSubList == null) {
            mSubOpen = false;
            return;
        }

        if (mSubOpen) {
            mPanelList.setDescendantFocusability(mSubDescendantFocusability);
        }

        mSubOpen = false;
        mSubStack.clear();
        mSubParents.clear();
        mSubList.animate().cancel();
        mPanelList.animate().cancel();
        mSubList.setVisibility(View.INVISIBLE);
        mPanelList.setTranslationX(0);
        mSubAdapter.clear();
    }

    private boolean isRadioSelected(OptionCategory category, OptionItem option) {
        OptionItem override = mRadioOverride.get(category);
        return override != null ? override == option : option.isSelected();
    }

    private void onSubItemClicked(OptionItem option) {
        if (mSubCategory == null) {
            return;
        }

        if (option instanceof SubMenuOptionItem) {
            pushSub((SubMenuOptionItem) option);
            return;
        }

        if (mSubCategory.type == OptionCategory.TYPE_RADIO_LIST) {
            option.onSelect(true);
            mRadioOverride.put(mSubCategory, option);
            mPanelAdapter.notifyArrayItemRangeChanged(0, mPanelAdapter.size());

            if (!mSubStack.isEmpty()) {
                popSub(); // a nested radio list: back to its parent list (it shows the new value)
            } else {
                closeSub(null);
            }
        } else {
            boolean selected = !option.isSelected();

            if (selected) {
                OptionItem[] radioItems = option.getRadio();
                if (radioItems != null) {
                    for (OptionItem radioItem : radioItems) {
                        radioItem.onSelect(false);
                    }
                }
            }

            option.onSelect(selected);
            mSubAdapter.notifyArrayItemRangeChanged(0, mSubAdapter.size());
        }
    }

    private final class SubItemPresenter extends Presenter {
        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.settings_panel_item, parent, false);
            view.setFocusable(true);
            view.setFocusableInTouchMode(true);

            view.setOnClickListener(v -> {
                if (v.getTag() instanceof OptionItem) {
                    onSubItemClicked((OptionItem) v.getTag());
                }
            });
            view.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.getAction() == KeyEvent.ACTION_UP) {
                        popSub();
                    }
                    return true;
                }
                // RIGHT opens the nested list (same as click)
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && v.getTag() instanceof SubMenuOptionItem) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        pushSub((SubMenuOptionItem) v.getTag());
                    }
                    return true;
                }
                return false;
            });

            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(ViewHolder viewHolder, Object item) {
            OptionItem option = (OptionItem) item;
            View view = viewHolder.view;
            view.setTag(option);

            ((TextView) view.findViewById(R.id.settings_panel_item_title)).setText(option.getTitle());
            TextView value = view.findViewById(R.id.settings_panel_item_value);
            value.setVisibility(View.GONE);

            ImageView icon = view.findViewById(R.id.settings_panel_item_switch);

            if (option instanceof SubMenuOptionItem) {
                CharSequence text = ((SubMenuOptionItem) option).getValue();
                value.setText(text);
                value.setVisibility(text != null ? View.VISIBLE : View.GONE);
                icon.setVisibility(View.GONE);
                return;
            }

            icon.setVisibility(View.VISIBLE);

            if (mSubCategory != null && mSubCategory.type == OptionCategory.TYPE_RADIO_LIST) {
                icon.setImageResource(isRadioSelected(mSubCategory, option) ? R.drawable.settings_radio_on : R.drawable.settings_radio_off);
            } else {
                icon.setImageResource(option.isSelected() ? R.drawable.settings_check_on : R.drawable.settings_check_off);
            }
        }

        @Override
        public void onUnbindViewHolder(ViewHolder viewHolder) {
            viewHolder.view.setTag(null);
        }
    }

    private final class ItemPresenter extends Presenter {
        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.settings_list_item, parent, false);
            ViewHolder holder = new ViewHolder(view);

            view.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus && v.getTag() instanceof SettingsItem) {
                    mFocusedView = v;
                    SettingsItem item = (SettingsItem) v.getTag();
                    if (item != mFocusedItem) {
                        loadPanel(item);
                    }
                }
            });
            view.setOnClickListener(v -> {
                if (v.getTag() instanceof SettingsItem) {
                    onItemClicked((SettingsItem) v.getTag());
                }
            });
            // RIGHT enters the sub items of the focused setting (no click needed)
            view.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && mPanelAdapter.size() > 0
                        && v.getTag() instanceof SettingsItem && v.getTag() == mFocusedItem) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        disarmCapture();
                        activatePanel();
                    }
                    return true;
                }
                return false;
            });

            return holder;
        }

        @Override
        public void onBindViewHolder(ViewHolder viewHolder, Object item) {
            viewHolder.view.setTag(item);
            viewHolder.view.setActivated(item == mFocusedItem);
            SettingsItem settingsItem = (SettingsItem) item;
            ((TextView) viewHolder.view.findViewById(R.id.settings_list_title)).setText(settingsItem.title);
            ImageView icon = viewHolder.view.findViewById(R.id.settings_list_icon);
            if (settingsItem.imageResId > 0) {
                icon.setImageDrawable(ContextCompat.getDrawable(viewHolder.view.getContext(), settingsItem.imageResId));
                icon.setVisibility(View.VISIBLE);
            } else {
                icon.setVisibility(View.INVISIBLE);
            }
        }

        @Override
        public void onUnbindViewHolder(ViewHolder viewHolder) {
            viewHolder.view.setTag(null);
        }
    }

    private final class PanelItemPresenter extends Presenter {
        @Override
        public ViewHolder onCreateViewHolder(ViewGroup parent) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.settings_panel_item, parent, false);

            view.setOnClickListener(v -> {
                if (v.getTag() instanceof OptionCategory) {
                    onPanelItemClicked((OptionCategory) v.getTag());
                }
            });
            view.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.getAction() == KeyEvent.ACTION_UP) {
                        deactivatePanel();
                    }
                    return true;
                }
                // RIGHT opens the nested list (same as click)
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && v.getTag() instanceof OptionCategory) {
                    OptionCategory category = (OptionCategory) v.getTag();
                    if (category.type == OptionCategory.TYPE_RADIO_LIST || category.type == OptionCategory.TYPE_CHECKBOX_LIST
                            || (category.type == OptionCategory.TYPE_STRING_LIST && hasSubMenus(category))) {
                        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                            onPanelItemClicked(category);
                        }
                    }
                    return true; // never leave the panel to the right
                }
                return false;
            });

            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(ViewHolder viewHolder, Object item) {
            OptionCategory category = (OptionCategory) item;
            OptionItem first = category.options.get(0);
            View view = viewHolder.view;

            view.setTag(category);
            view.setFocusable(mPanelActive);
            view.setFocusableInTouchMode(mPanelActive);

            CharSequence title = category.title != null ? category.title : first.getTitle();
            ((TextView) view.findViewById(R.id.settings_panel_item_title)).setText(title);

            TextView value = view.findViewById(R.id.settings_panel_item_value);
            ImageView toggle = view.findViewById(R.id.settings_panel_item_switch);
            value.setVisibility(View.GONE);
            toggle.setVisibility(View.GONE);

            if (category.type == OptionCategory.TYPE_SINGLE_SWITCH) {
                toggle.setImageResource(first.isSelected() ? R.drawable.settings_check_on : R.drawable.settings_check_off);
                toggle.setVisibility(View.VISIBLE);
            } else if (category.type == OptionCategory.TYPE_RADIO_LIST) {
                for (OptionItem option : category.options) {
                    if (isRadioSelected(category, option)) {
                        value.setText(option.getTitle());
                        value.setVisibility(View.VISIBLE);
                        break;
                    }
                }
            }
        }

        @Override
        public void onUnbindViewHolder(ViewHolder viewHolder) {
            viewHolder.view.setTag(null);
        }
    }
}
