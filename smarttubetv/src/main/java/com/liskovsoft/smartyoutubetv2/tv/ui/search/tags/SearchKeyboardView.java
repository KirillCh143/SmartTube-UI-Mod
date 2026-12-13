package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * On-screen keyboard of the search page: letters (alphabet order, 8 keys per row) or symbols (7 keys per row),
 * the right column (backspace / symbols switch / language) and the row of the buttons (space, clear, search).
 */
public class SearchKeyboardView extends LinearLayout {
    public interface Listener {
        void onKeyText(String text);
        void onBackspace();
        void onBackspaceLong();
        void onSpace();
        void onClear();
        void onSearch();
        void onLanguageClicked();
    }

    private static final int LETTER_COLUMNS = 8;
    private static final int SYMBOL_COLUMNS = 7;
    private static final String[] SYMBOLS = {
            "123&#()",
            "456@!?:",
            "789.-_\"",
            "0/$%+[]"
    };

    private static final int CELL_DP = 33;
    private static final int RIGHT_CELL_DP = 54;
    private static final int BUTTON_HEIGHT_DP = 27;

    private Listener mListener;
    private SearchLanguages.Language mLanguage;
    private boolean mSymbols;
    private int mResultsFocusId;
    private View mFirstKey;
    private View mSearchButton;
    private View mLanguageKey;
    private View mSwitchKey;
    private final List<View> mBottomViews = new ArrayList<>();

    public SearchKeyboardView(Context context) {
        this(context, null);
    }

    public SearchKeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        // Focus: don't take it by yourself, only the keys
        setFocusable(false);
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    public void setLanguage(SearchLanguages.Language language) {
        mLanguage = language;
        mSymbols = false;
        rebuild();
    }

    public SearchLanguages.Language getLanguage() {
        return mLanguage;
    }

    /**
     * Where the focus goes after "down" from the bottom row (results rows). 0 - nowhere
     */
    public void setResultsFocusId(int viewId) {
        mResultsFocusId = viewId;

        for (View view : mBottomViews) {
            // No results: "down" must not leave the keyboard (the suggestions list is below the row too)
            view.setNextFocusDownId(viewId != 0 ? viewId : view.getId());
        }

        // The cell below the language / symbols keys is empty: go to the search button
        if (mSearchButton != null) {
            if (mLanguageKey != null) {
                mLanguageKey.setNextFocusDownId(mSearchButton.getId());
            }
            if (mSymbols && mSwitchKey != null) {
                mSwitchKey.setNextFocusDownId(mSearchButton.getId());
            }
        }
    }

    public boolean focusFirstKey() {
        return mFirstKey != null && mFirstKey.requestFocus();
    }

    public boolean focusSearchButton() {
        return mSearchButton != null && mSearchButton.requestFocus();
    }

    public boolean focusLanguageKey() {
        return mLanguageKey != null && mLanguageKey.requestFocus();
    }

    private void rebuild() {
        View focused = findFocus();
        boolean hadFocus = focused != null;

        removeAllViews();
        mBottomViews.clear();
        mFirstKey = null;
        mSearchButton = null;
        mLanguageKey = null;
        mSwitchKey = null;

        int columns;
        List<String> keys = new ArrayList<>();

        if (mSymbols) {
            columns = SYMBOL_COLUMNS;
            for (String row : SYMBOLS) {
                for (int i = 0; i < row.length(); i++) {
                    keys.add(String.valueOf(row.charAt(i)));
                }
            }
        } else {
            columns = LETTER_COLUMNS;
            String letters = mLanguage != null ? mLanguage.letters : "";
            for (int i = 0; i < letters.length(); i++) {
                keys.add(String.valueOf(letters.charAt(i)));
            }
        }

        int rows = Math.max(4, (keys.size() + columns - 1) / columns);

        for (int row = 0; row < rows; row++) {
            LinearLayout line = new LinearLayout(getContext());
            line.setOrientation(HORIZONTAL);
            line.setClipChildren(false);
            // The keys have different text sizes: don't shift them
            line.setBaselineAligned(false);

            for (int col = 0; col < columns; col++) {
                int index = row * columns + col;

                if (index < keys.size()) {
                    View key = createLetterKey(keys.get(index));
                    line.addView(key, new LayoutParams(dp(CELL_DP), dp(CELL_DP)));
                    if (mFirstKey == null) {
                        mFirstKey = key;
                    }
                } else {
                    // Empty cell
                    line.addView(new View(getContext()), new LayoutParams(dp(CELL_DP), dp(CELL_DP)));
                }
            }

            View special = createSpecialKey(row);
            if (special != null) {
                line.addView(special, new LayoutParams(dp(RIGHT_CELL_DP), dp(CELL_DP)));
            }

            addView(line, new LayoutParams(LayoutParams.WRAP_CONTENT, dp(CELL_DP)));
        }

        addView(createButtonsRow(columns));

        setResultsFocusId(mResultsFocusId);

        if (hadFocus) {
            // The page has been switched: keep the focus on the switch key
            post(new Runnable() {
                @Override
                public void run() {
                    if (mSwitchKey != null) {
                        mSwitchKey.requestFocus();
                    }
                }
            });
        }
    }

    private View createLetterKey(final String label) {
        TextView key = new TextView(getContext());
        key.setText(mSymbols ? label : label.toUpperCase(mLanguage != null ? mLanguage.locale : java.util.Locale.getDefault()));
        key.setGravity(Gravity.CENTER);
        key.setTextSize(18);
        key.setTextColor(ContextCompat.getColorStateList(getContext(), R.color.search_key_text));
        key.setBackgroundResource(R.drawable.search_key_bg);
        key.setFocusable(true);
        key.setClickable(true);
        key.setIncludeFontPadding(false);

        final String typed = mSymbols ? label : label.toLowerCase(mLanguage != null ? mLanguage.locale : java.util.Locale.getDefault());

        key.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mListener != null) {
                    mListener.onKeyText(typed);
                }
            }
        });

        return key;
    }

    /**
     * Right column: backspace, symbols switch, language
     */
    private View createSpecialKey(int row) {
        if (row == 0) {
            ImageView key = createIconKey(R.drawable.ic_search_backspace, 14, 6);
            key.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mListener != null) {
                        mListener.onBackspace();
                    }
                }
            });
            key.setOnLongClickListener(new OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    if (mListener != null) {
                        mListener.onBackspaceLong();
                    }
                    return true;
                }
            });
            return key;
        } else if (row == 1) {
            TextView key = new TextView(getContext());
            key.setText(mSymbols ? R.string.search_key_letters : R.string.search_key_symbols);
            key.setGravity(Gravity.CENTER);
            key.setTextSize(13);
            key.setTypeface(Typeface.DEFAULT_BOLD);
            key.setTextColor(ContextCompat.getColorStateList(getContext(), R.color.search_key_text));
            key.setBackgroundResource(R.drawable.search_key_bg);
            key.setFocusable(true);
            key.setClickable(true);
            key.setIncludeFontPadding(false);
            key.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    mSymbols = !mSymbols;
                    rebuild();
                }
            });
            mSwitchKey = key;
            return key;
        } else if (row == 2 && !mSymbols) {
            ImageView key = createIconKey(R.drawable.ic_search_globe, 14, 8);
            key.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mListener != null) {
                        mListener.onLanguageClicked();
                    }
                }
            });
            mLanguageKey = key;
            return key;
        }

        return null;
    }

    private ImageView createIconKey(int iconResId, int paddingH, int paddingV) {
        ImageView key = new ImageView(getContext());
        key.setImageResource(iconResId);
        key.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        key.setBackgroundResource(R.drawable.search_key_bg);
        // The inset background overwrites the padding: set it after the background
        key.setPadding(dp(paddingH), dp(paddingV), dp(paddingH), dp(paddingV));
        ImageViewCompat.setImageTintList(key, ContextCompat.getColorStateList(getContext(), R.color.search_key_text));
        key.setFocusable(true);
        key.setClickable(true);
        return key;
    }

    /**
     * Space, clear, search: centered under the letters
     */
    private View createButtonsRow(int columns) {
        FrameLayout frame = new FrameLayout(getContext());
        frame.setClipChildren(false);

        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView space = createButton(R.string.search_key_space, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mListener != null) {
                    mListener.onSpace();
                }
            }
        });
        TextView clear = createButton(R.string.search_key_clear, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mListener != null) {
                    mListener.onClear();
                }
            }
        });
        TextView search = createButton(R.string.search_key_search, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mListener != null) {
                    mListener.onSearch();
                }
            }
        });

        mSearchButton = search;
        mBottomViews.add(space);
        mBottomViews.add(clear);
        mBottomViews.add(search);

        row.addView(space);
        row.addView(clear);
        row.addView(search);

        frame.addView(row, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(CELL_DP), Gravity.CENTER_HORIZONTAL));

        // The width of the letters area, the row is centered inside it
        LayoutParams params = new LayoutParams(dp(CELL_DP) * columns, dp(CELL_DP));
        frame.setLayoutParams(params);

        return frame;
    }

    private TextView createButton(int textResId, OnClickListener listener) {
        TextView button = new TextView(getContext());
        button.setText(textResId);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(12);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setTextColor(ContextCompat.getColorStateList(getContext(), R.color.search_key_text));
        button.setBackgroundResource(R.drawable.search_button_bg);
        button.setMinWidth(Math.round(65.5f * getResources().getDisplayMetrics().density));
        button.setPadding(dp(5), 0, dp(5), 0);
        button.setFocusable(true);
        button.setClickable(true);
        button.setIncludeFontPadding(false);
        button.setId(View.generateViewId());
        button.setOnClickListener(listener);

        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(BUTTON_HEIGHT_DP));
        params.leftMargin = dp(3);
        params.rightMargin = Math.round(3.5f * getResources().getDisplayMetrics().density);
        button.setLayoutParams(params);

        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
