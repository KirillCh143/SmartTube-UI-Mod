package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.search.vineyard.Tag;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Controller of the "TV" search page: on-screen keyboard, suggestions/history list, language picker,
 * collapsing of the keyboard when the focus goes to the results.<br/>
 * The search bar and the results rows are still owned by the leanback search fragment.
 */
public class SearchPageController implements SearchKeyboardView.Listener {
    public interface Host {
        /** Current text of the search field */
        String getQuery();
        /** Change the text of the search field (suggestions are reloaded) */
        void setQuery(String query);
        /** Submit the current text */
        void submitQuery();
        /** Search for the suggestion/history item */
        void submitSuggestion(String query);
        void onSuggestionLongClick(Tag tag);
        void onAboutResultsClicked();
        void finishPage();
        boolean hasResults();
        /** Position of the selected results row */
        int getSelectedRow();
    }

    private static final int MAX_SUGGESTIONS = 10;
    private static final int MAX_SUGGESTIONS_WITH_RESULTS = 5;
    private boolean mLoading;

    private final Host mHost;
    private final Context mContext;
    private final View mRoot;
    private final View mContent;
    private final View mSearchBar;
    private final View mSearchField;
    private final View mAboutButton;
    private final View mKeyboardArea;
    private final View mResultsFrame;
    private final SearchKeyboardView mKeyboard;
    private final View mBackButton;
    private final RecyclerView mSuggestionsView;
    private final SuggestionsAdapter mSuggestionsAdapter;
    private final View mLanguageOverlay;
    private final RecyclerView mLanguageList;
    private final LanguageAdapter mLanguageAdapter;

    private final int mFieldWidth;
    private final int mCompactFieldWidth;
    private final int mAboutMarginKeyboard;
    private final int mAboutMarginCompact;
    private final int mTopExpanded;
    private final int mTopCollapsed;

    private boolean mCollapsed;
    private ViewTreeObserver.OnGlobalFocusChangeListener mFocusListener;

    public SearchPageController(View root, Host host) {
        mHost = host;
        mRoot = root;
        mContext = root.getContext();

        mContent = root.findViewById(R.id.search_content);
        mSearchBar = root.findViewById(R.id.lb_search_bar);
        mSearchField = root.findViewById(androidx.leanback.R.id.lb_search_bar_items);
        mAboutButton = root.findViewById(R.id.search_about_results);
        mKeyboardArea = root.findViewById(R.id.search_keyboard_area);
        mResultsFrame = root.findViewById(R.id.lb_results_frame);
        mKeyboard = root.findViewById(R.id.search_keyboard);
        mBackButton = root.findViewById(R.id.search_back_button);
        mSuggestionsView = root.findViewById(R.id.search_suggestions);
        mLanguageOverlay = root.findViewById(R.id.search_language_overlay);
        mLanguageList = root.findViewById(R.id.search_language_list);

        mFieldWidth = mContext.getResources().getDimensionPixelSize(androidx.leanback.R.dimen.lb_search_bar_items_width);
        mCompactFieldWidth = mContext.getResources().getDimensionPixelSize(R.dimen.search_compact_field_width);
        mAboutMarginKeyboard = mContext.getResources().getDimensionPixelSize(R.dimen.search_about_margin_keyboard);
        mAboutMarginCompact = mContext.getResources().getDimensionPixelSize(androidx.leanback.R.dimen.lb_search_bar_items_margin_start);
        mTopExpanded = mContext.getResources().getDimensionPixelSize(R.dimen.search_results_top_expanded);
        mTopCollapsed = mContext.getResources().getDimensionPixelSize(R.dimen.search_results_top_collapsed);

        mKeyboard.setListener(this);
        mKeyboard.setLanguage(SearchLanguages.getCurrent(mContext));

        mSuggestionsAdapter = new SuggestionsAdapter();
        mSuggestionsView.setLayoutManager(new LinearLayoutManager(mContext));
        mSuggestionsView.setAdapter(mSuggestionsAdapter);
        mSuggestionsView.setItemAnimator(null);

        mLanguageAdapter = new LanguageAdapter();
        mLanguageList.setLayoutManager(new LinearLayoutManager(mContext));
        mLanguageList.setAdapter(mLanguageAdapter);
        mLanguageList.setItemAnimator(null);

        mBackButton.setOnClickListener(v -> mHost.finishPage());
        mAboutButton.setOnClickListener(v -> mHost.onAboutResultsClicked());

        mFocusListener = (oldFocus, newFocus) -> onFocusChanged(newFocus);
        mRoot.getViewTreeObserver().addOnGlobalFocusChangeListener(mFocusListener);

        updateLayout();
    }

    public void release() {
        ViewTreeObserver observer = mRoot.getViewTreeObserver();

        if (observer.isAlive() && mFocusListener != null) {
            observer.removeOnGlobalFocusChangeListener(mFocusListener);
        }

        mFocusListener = null;
    }

    // ===== Page state =====

    /**
     * Call when the results have been added/removed or the search bar became visible/hidden
     */
    public void updateLayout() {
        View focused = mRoot.findFocus();

        if (focused != null) {
            if (isInside(focused, mResultsFrame)) {
                mCollapsed = true;
            } else if (isInside(focused, mKeyboardArea)) {
                mCollapsed = false;
            }
        }

        boolean hasResults = mHost.hasResults();
        boolean collapsed = mCollapsed && hasResults;
        boolean barVisible = mSearchBar.getVisibility() == View.VISIBLE;

        mKeyboardArea.setVisibility(collapsed ? View.GONE : View.VISIBLE);
        mAboutButton.setVisibility(hasResults ? View.VISIBLE : View.GONE);

        // The compact search field when the keyboard is hidden
        int fieldWidth = collapsed ? mCompactFieldWidth : mFieldWidth;
        ViewGroup.LayoutParams fieldParams = mSearchField.getLayoutParams();
        if (fieldParams.width != fieldWidth) {
            fieldParams.width = fieldWidth;
            mSearchField.setLayoutParams(fieldParams);
        }

        // Keyboard mode: the round icon is centered over the right key column; otherwise the same gap as the voice button
        int aboutMargin = collapsed ? mAboutMarginCompact : mAboutMarginKeyboard;
        ViewGroup.MarginLayoutParams aboutParams = (ViewGroup.MarginLayoutParams) mAboutButton.getLayoutParams();
        if (aboutParams.getMarginStart() != aboutMargin) {
            aboutParams.setMarginStart(aboutMargin);
            mAboutButton.setLayoutParams(aboutParams);
        }

        int top = collapsed ? (barVisible ? mTopCollapsed : 0) : mTopExpanded;
        ViewGroup.MarginLayoutParams resultsParams = (ViewGroup.MarginLayoutParams) mResultsFrame.getLayoutParams();
        if (resultsParams.topMargin != top) {
            resultsParams.topMargin = top;
            mResultsFrame.setLayoutParams(resultsParams);
        }

        refreshSuggestionsLimit();
    }

    private void onFocusChanged(View newFocus) {
        if (newFocus == null) {
            return;
        }

        boolean inResults = isInside(newFocus, mResultsFrame);
        boolean inKeyboard = isInside(newFocus, mKeyboardArea);

        if ((inResults && !mCollapsed) || (inKeyboard && mCollapsed)) {
            mCollapsed = inResults;
            updateLayout();
        }
    }

    private static boolean isInside(View view, View parent) {
        if (view == parent) {
            return true;
        }

        ViewParent current = view.getParent();

        while (current != null) {
            if (current == parent) {
                return true;
            }
            current = current.getParent();
        }

        return false;
    }

    public void focusSearchButton() {
        if (!mKeyboard.focusSearchButton()) {
            focusKeyboard();
        }
    }

    public void focusKeyboard() {
        // The page may be not laid out yet (the fragment has just been created)
        if (!mKeyboard.focusFirstKey()) {
            mKeyboard.post(() -> mKeyboard.focusFirstKey());
        }
    }

    /**
     * Results are shown and keyboard is hidden: "up" from the first row returns to the keyboard
     *
     * @return true if the event is consumed
     */
    public boolean onDpadUp() {
        if (isLanguagePanelOpen()) {
            return false;
        }

        View focused = mRoot.findFocus();

        if (mCollapsed && mHost.hasResults() && focused != null && isInside(focused, mResultsFrame) && mHost.getSelectedRow() <= 0) {
            mCollapsed = false;
            updateLayout();
            if (!mKeyboard.focusSearchButton()) {
                focusKeyboard();
            }
            return true;
        }

        return false;
    }

    /**
     * @return true if the back key is consumed
     */
    public boolean onBackPressed() {
        if (isLanguagePanelOpen()) {
            closeLanguagePanel();
            return true;
        }

        View focused = mRoot.findFocus();

        if (mCollapsed && mHost.hasResults() && focused != null && isInside(focused, mResultsFrame)) {
            mCollapsed = false;
            updateLayout();
            if (!mKeyboard.focusSearchButton()) {
                focusKeyboard();
            }
            return true;
        }

        return false;
    }

    public void setResultsFocusId(int viewId) {
        mKeyboard.setResultsFocusId(viewId);
    }

    // ===== Suggestions =====

    public void setSuggestions(List<Tag> tags, String query) {
        mSuggestionsAdapter.setItems(tags, query);
    }

    public void removeSuggestion(Tag tag) {
        mSuggestionsAdapter.remove(tag);
    }

    public void clearSuggestions() {
        mSuggestionsAdapter.setItems(null, "");
    }

    /**
     * The results are being loaded: the short list of the suggestions (the skeleton of the results must stay visible)
     */
    public void setLoading(boolean loading) {
        if (mLoading != loading) {
            mLoading = loading;
            refreshSuggestionsLimit();
        }
    }

    private void refreshSuggestionsLimit() {
        mSuggestionsAdapter.setLimit(mHost.hasResults() || mLoading ? MAX_SUGGESTIONS_WITH_RESULTS : MAX_SUGGESTIONS);
    }

    /** History (empty field) has as many items as the suggestions */
    private int getLimit() {
        return mSuggestionsAdapter.mLimit;
    }

    // ===== Keyboard =====

    @Override
    public void onKeyText(String text) {
        mHost.setQuery(mHost.getQuery() + text);
    }

    @Override
    public void onBackspace() {
        String query = mHost.getQuery();

        if (!TextUtils.isEmpty(query)) {
            mHost.setQuery(query.substring(0, query.length() - 1));
        }
    }

    @Override
    public void onBackspaceLong() {
        mHost.setQuery("");
    }

    @Override
    public void onSpace() {
        String query = mHost.getQuery();

        // No leading and double spaces
        if (!TextUtils.isEmpty(query) && !query.endsWith(" ")) {
            mHost.setQuery(query + " ");
        }
    }

    @Override
    public void onClear() {
        mHost.setQuery("");
    }

    @Override
    public void onSearch() {
        mHost.submitQuery();
    }

    @Override
    public void onLanguageClicked() {
        openLanguagePanel();
    }

    // ===== Language picker =====

    public boolean isLanguagePanelOpen() {
        return mLanguageOverlay.getVisibility() == View.VISIBLE;
    }

    public void openLanguagePanel() {
        mLanguageAdapter.reload();
        mLanguageOverlay.setAlpha(0f);
        mLanguageOverlay.setVisibility(View.VISIBLE);
        mLanguageOverlay.animate().alpha(1f).setDuration(150).start();

        // Nothing below the picker should take the focus
        ((ViewGroup) mContent).setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);

        mLanguageList.post(() -> {
            int position = mLanguageAdapter.getInitialFocusPosition();
            mLanguageList.scrollToPosition(position);
            mLanguageList.post(() -> {
                RecyclerView.ViewHolder holder = mLanguageList.findViewHolderForAdapterPosition(position);
                if (holder != null) {
                    holder.itemView.requestFocus();
                }
            });
        });
    }

    public void closeLanguagePanel() {
        mLanguageOverlay.animate().cancel();
        mLanguageOverlay.setVisibility(View.GONE);
        ((ViewGroup) mContent).setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

        if (!mKeyboard.focusLanguageKey()) {
            focusKeyboard();
        }
    }

    private void onLanguageSelected(SearchLanguages.Language language) {
        SearchLanguages.select(mContext, language);
        mKeyboard.setLanguage(language);
        closeLanguagePanel();
    }

    // ===== Adapters =====

    private final class SuggestionsAdapter extends RecyclerView.Adapter<SuggestionsAdapter.Holder> {
        private final List<Tag> mAll = new ArrayList<>();
        private final List<Tag> mShown = new ArrayList<>();
        private String mQuery = "";
        private int mLimit = MAX_SUGGESTIONS;

        void setItems(List<Tag> tags, String query) {
            mAll.clear();

            if (tags != null) {
                mAll.addAll(tags);
            }

            mQuery = query != null ? query : "";
            rebuild();
        }

        void setLimit(int limit) {
            if (mLimit != limit) {
                mLimit = limit;
                rebuild();
            }
        }

        void remove(Tag tag) {
            mAll.remove(tag);
            rebuild();
        }

        private void rebuild() {
            mShown.clear();
            mShown.addAll(mAll.subList(0, Math.min(mAll.size(), getLimit())));
            notifyDataSetChanged();
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.search_suggestion_item, parent, false));
        }

        @Override
        public void onBindViewHolder(Holder holder, int position) {
            final Tag tag = mShown.get(position);
            String text = tag.tag != null ? tag.tag : "";

            // History (empty field) or suggestions (typed text)
            holder.icon.setImageResource(TextUtils.isEmpty(mQuery) ? R.drawable.icon_history : R.drawable.action_search);

            SpannableString styled = new SpannableString(text);
            int typed = 0;

            if (!TextUtils.isEmpty(mQuery) && text.toLowerCase(Locale.getDefault()).startsWith(mQuery.toLowerCase(Locale.getDefault()))) {
                typed = Math.min(mQuery.length(), text.length());
            }

            // The typed part is regular, the completion is bold
            if (typed < text.length()) {
                styled.setSpan(new StyleSpan(Typeface.BOLD), typed, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            holder.text.setText(styled);

            holder.itemView.setOnClickListener(v -> mHost.submitSuggestion(tag.tag));
            holder.itemView.setOnLongClickListener(v -> {
                mHost.onSuggestionLongClick(tag);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return mShown.size();
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView text;

            Holder(View itemView) {
                super(itemView);
                icon = itemView.findViewById(R.id.search_suggestion_icon);
                text = itemView.findViewById(R.id.search_suggestion_text);
            }
        }
    }

    private final class LanguageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_HEADER = 0;
        private static final int TYPE_SECTION = 1;
        private static final int TYPE_LANGUAGE = 2;

        private final List<Object> mItems = new ArrayList<>();
        private SearchLanguages.Language mCurrent;

        void reload() {
            mItems.clear();
            mCurrent = SearchLanguages.getCurrent(mContext);

            mItems.add(TYPE_HEADER);
            mItems.add(mContext.getString(com.liskovsoft.smartyoutubetv2.common.R.string.search_language_recent));
            mItems.addAll(SearchLanguages.getRecent(mContext));
            mItems.add(mContext.getString(com.liskovsoft.smartyoutubetv2.common.R.string.search_language_all));
            mItems.addAll(SearchLanguages.getOthers(mContext));

            notifyDataSetChanged();
        }

        /** The first item of the list is focused (the selected one is the second in the "recent") */
        int getInitialFocusPosition() {
            for (int i = 0; i < mItems.size(); i++) {
                if (mItems.get(i) instanceof SearchLanguages.Language) {
                    return i;
                }
            }

            return 0;
        }

        @Override
        public int getItemViewType(int position) {
            Object item = mItems.get(position);

            if (item instanceof SearchLanguages.Language) {
                return TYPE_LANGUAGE;
            }

            return item instanceof String ? TYPE_SECTION : TYPE_HEADER;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());

            switch (viewType) {
                case TYPE_HEADER:
                    return new RecyclerView.ViewHolder(inflater.inflate(R.layout.search_language_header, parent, false)) {};
                case TYPE_SECTION:
                    return new RecyclerView.ViewHolder(inflater.inflate(R.layout.search_language_section, parent, false)) {};
                default:
                    return new LanguageHolder(inflater.inflate(R.layout.search_language_item, parent, false));
            }
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            Object item = mItems.get(position);

            if (holder instanceof LanguageHolder) {
                final SearchLanguages.Language language = (SearchLanguages.Language) item;
                LanguageHolder languageHolder = (LanguageHolder) holder;

                languageHolder.name.setText(language.name);
                languageHolder.check.setVisibility(language.equals(mCurrent) ? View.VISIBLE : View.GONE);
                languageHolder.itemView.setOnClickListener(v -> onLanguageSelected(language));
            } else if (item instanceof String) {
                ((TextView) holder.itemView).setText((String) item);
            }
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        final class LanguageHolder extends RecyclerView.ViewHolder {
            final TextView name;
            final ImageView check;

            LanguageHolder(View itemView) {
                super(itemView);
                name = itemView.findViewById(R.id.search_language_name);
                check = itemView.findViewById(R.id.search_language_check);
            }
        }
    }
}
