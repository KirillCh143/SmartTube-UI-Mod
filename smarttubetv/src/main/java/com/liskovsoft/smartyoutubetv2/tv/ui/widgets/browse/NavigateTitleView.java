package com.liskovsoft.smartyoutubetv2.tv.ui.widgets.browse;

import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.SearchOrbView;
import androidx.leanback.widget.SearchOrbView.Colors;
import androidx.leanback.widget.TitleView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.target.SimpleTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.locale.LocaleUtility;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.LanguageSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener;
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tooltips.TooltipCompatHandler;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.search.LongClickSearchOrbView;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.DateTimeView;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

import java.util.Locale;

import static androidx.leanback.widget.TitleViewAdapter.BRANDING_VIEW_VISIBLE;
import static androidx.leanback.widget.TitleViewAdapter.FULL_VIEW_VISIBLE;
import static androidx.leanback.widget.TitleViewAdapter.SEARCH_VIEW_VISIBLE;

/**
 * View that supports dpad navigation between children<br/>
 * NOTE: You should set android:nextFocusLeft and android:nextFocusRight<br/>
 * https://stackoverflow.com/questions/38169378/use-multiple-orb-buttons-or-other-buttons-in-the-leanbacks-title-view<br/>
 * https://stackoverflow.com/questions/40802470/add-button-to-browsefragment
 */
public class NavigateTitleView extends TitleView implements OnDataChange, AccountChangeListener {
    private LongClickSearchOrbView mAccountView;
    private SearchOrbView mLanguageView;
    private SearchOrbView mExitPip;
    private TextView mPipTitle;
    private int mSearchVisibility = View.INVISIBLE;
    private int mBrandingVisibility = View.INVISIBLE;
    private DateTimeView mGlobalClock;
    private DateTimeView mGlobalDate;
    private SearchOrbView mSearchOrbView;
    private View mSearchPill;
    private TextView mAccountName;
    private Colors mAccountNormalColors;
    // Where the focus was before it came to the header (the sidebar or the content)
    private boolean mFocusWasInSidebar;
    private View mAccountGroup;
    private boolean mIsSidebarExpanded = true;
    private String mAccountNameText;
    private boolean mInitDone;
    private int mFlags = FULL_VIEW_VISIBLE;
    private int mIconWidth;
    private int mIconHeight;
    private boolean mIsSearchOrbEnabled;
    private boolean mIsAccountViewEnabled;
    private boolean mIsLanguageViewEnabled;
    private boolean mIsGlobalClockEnabled;

    public NavigateTitleView(Context context) {
        super(context);
    }

    public NavigateTitleView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public NavigateTitleView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        // findViewById is null in constructor. Init mAccountView later.
    }

    @Override
    public View focusSearch(View focused, int direction) {
        View nextFoundFocusableViewInLayout = null;

        // Only concerned about focusing left and right at the moment
        if (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT) {

            // Try to find the next focusable item in this layout for the supplied direction
            int nextFoundFocusableViewInLayoutId = -1;
            switch(direction) {
                case View.FOCUS_LEFT :
                    nextFoundFocusableViewInLayoutId = focused.getNextFocusLeftId();
                    break;
                case View.FOCUS_RIGHT :
                    nextFoundFocusableViewInLayoutId = focused.getNextFocusRightId();
                    break;
            }

            // View id for next focus direction found....get the View
            if (nextFoundFocusableViewInLayoutId != -1) {
                nextFoundFocusableViewInLayout = findViewById(nextFoundFocusableViewInLayoutId);
            }
        }

        //  Return the found View in the layout if it's focusable
        if (nextFoundFocusableViewInLayout != null && nextFoundFocusableViewInLayout != focused && nextFoundFocusableViewInLayout.isFocusable()) {
            if (nextFoundFocusableViewInLayout.getVisibility() == View.VISIBLE) {
                return nextFoundFocusableViewInLayout;
            } else {
                return focusSearch(nextFoundFocusableViewInLayout, direction);
            }
        } else {
            // No focusable view found in layout...propagate to super (should invoke the BrowseFrameLayout.OnFocusSearchListener
            return super.focusSearch(focused, direction);
        }
    }

    @Override
    protected boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
        // MOD: the profile is focused only when coming from the sidebar (upward).
        // When coming from the content (video cards) the search bar is focused.
        boolean fromSidebar = mFocusWasInSidebar;

        if (fromSidebar) {
            if (mAccountView != null && mAccountView.getVisibility() == View.VISIBLE && mAccountView.requestFocus()) {
                return true;
            }
        } else if (mSearchPill != null && mSearchPill.getVisibility() == View.VISIBLE && mSearchPill.requestFocus()) {
            return true;
        }

        // Gives focus to the SearchOrb first....if not...default to normal descendant focus search
        return getSearchAffordanceView().requestFocus() || super.onRequestFocusInDescendants(direction, previouslyFocusedRect);
    }

    private static boolean isInsideSidebar(View view) {
        while (view != null) {
            if (view.getId() == androidx.leanback.R.id.browse_headers) {
                return true;
            }
            view = view.getParent() instanceof View ? (View) view.getParent() : null;
        }

        return false;
    }

    @Override
    public void updateComponentsVisibility(int flags) {
        // Fix for: Fatal Exception: java.lang.IllegalStateException
        // Fragment has not been attached yet.
        // Inside: super.updateComponentsVisibility(flags);
        if (getWindowToken() == null) {
            return;
        }

        super.updateComponentsVisibility(flags);

        init();

        mFlags = flags;

        mSearchVisibility = (flags & SEARCH_VIEW_VISIBLE) == SEARCH_VIEW_VISIBLE
                ? View.VISIBLE : View.INVISIBLE;

        mBrandingVisibility = (flags & BRANDING_VIEW_VISIBLE) == BRANDING_VIEW_VISIBLE
                ? View.VISIBLE : View.INVISIBLE;

        if (mIsSearchOrbEnabled) {
            mSearchOrbView.setVisibility(View.GONE);
        }

        if (mIsAccountViewEnabled) {
            mAccountView.setVisibility(mSearchVisibility);
        }

        if (mIsLanguageViewEnabled) {
            mLanguageView.setVisibility(mSearchVisibility);
        }

        if (mExitPip != null && (PlaybackPresenter.instance(getContext()).isRunningInBackground() || mSearchVisibility != View.VISIBLE)) {
            mExitPip.setVisibility(mSearchVisibility);
            mPipTitle.setVisibility(mSearchVisibility);
        }

        if (mIsGlobalClockEnabled) {
            mGlobalClock.setVisibility(mBrandingVisibility);
        }

        if (mIsGlobalClockEnabled) {
            mGlobalDate.setVisibility(mBrandingVisibility);
        }

        updateSearchPillVisibility();
    }

    private void updateSearchPillVisibility() {
        if (mSearchPill != null) {
            // NOTE: mIsSearchOrbEnabled actually means "search button is hidden by user"
            mSearchPill.setVisibility(mIsSearchOrbEnabled ? View.GONE : mSearchVisibility);
        }
    }

    private void init() {
        if (mInitDone) {
            return;
        }

        MediaServiceManager.instance().addAccountListener(this);

        // Fixed header: rows that scroll under it must be hidden
        // The sidebar menu starts at the level of the page title: leave its strip above the header free
        final int bgColor = ContextCompat.getColor(getContext(), Helpers.getThemeAttr(getContext(), R.attr.shelfBackground));
        final int stripTop = getResources().getDimensionPixelSize(R.dimen.lb_browse_rows_margin_top)
                - getResources().getDimensionPixelSize(R.dimen.browse_headers_top_shift);
        final int sidebarWidth = getResources().getDimensionPixelSize(R.dimen.lb_browse_headers_width);
        final android.graphics.Paint bgPaint = new android.graphics.Paint();
        bgPaint.setColor(bgColor);
        setBackground(new android.graphics.drawable.Drawable() {
            @Override
            public void draw(android.graphics.Canvas canvas) {
                android.graphics.Rect b = getBounds();
                int cut = Math.min(stripTop, b.height());
                canvas.drawRect(b.left, b.top, b.right, b.top + cut, bgPaint);
                canvas.drawRect(b.left + sidebarWidth, b.top + cut, b.right, b.bottom, bgPaint);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        });

        setupButtons();

        MainUIData mainUIData = MainUIData.instance(getContext());
        mainUIData.setOnChange(this);

        mInitDone = true;
    }

    private void setupButtons() {
        MainUIData mainUIData = MainUIData.instance(getContext());

        mSearchOrbView = findViewById(R.id.title_orb);

        mAccountName = findViewById(R.id.account_name);
        mAccountGroup = findViewById(R.id.account_group);
        applySidebarState();

        mSearchPill = findViewById(R.id.title_search_pill);
        mSearchPill.setOnClickListener(v -> SearchPresenter.instance(getContext()).startSearch(null));
        // The focus is in the title bar: no page icon in the sidebar should look current (filled)
        mSearchPill.setOnFocusChangeListener((v, hasFocus) ->
                com.liskovsoft.smartyoutubetv2.tv.presenter.IconHeaderItemPresenter.setTitleFocused(hasFocus));

        mAccountView = findViewById(R.id.account_orb);
        // The avatar is smaller than the other orbs
        setOrbSize(mAccountView, getResources().getDimensionPixelSize(R.dimen.title_account_orb_size));
        setupAccountFocus(mAccountView);
        setupOrbFocus(mSearchOrbView);
        mAccountView.setOnOrbClickedListener(v -> AccountSelectionPresenter.instance(getContext()).nextAccountOrDialog());
        mAccountView.setOnOrbLongClickedListener(v -> {
            AccountSettingsPresenter.instance(getContext()).show();
            return true;
        });
        // No tooltip for the profile: the account name is already shown next to the avatar

        mLanguageView = findViewById(R.id.language_orb);
        mLanguageView.setOnOrbClickedListener(v -> LanguageSettingsPresenter.instance(getContext()).show());
        TooltipCompatHandler.setTooltipText(mLanguageView, getContext().getString(R.string.settings_language_country));

        mExitPip = findViewById(R.id.exit_pip);
        mPipTitle = findViewById(R.id.pip_title);
        mExitPip.setOnOrbClickedListener(v -> ViewManager.instance(getContext()).startView(PlaybackView.class));
        ViewUtil.enableMarquee(mPipTitle);
        ViewUtil.setTextScrollSpeed(mPipTitle, mainUIData.getCardTextScrollSpeed());
        TooltipCompatHandler.setTooltipText(mExitPip, getContext().getString(R.string.return_to_background_video));

        mGlobalClock = findViewById(R.id.global_time);
        mGlobalClock.showDate(false);

        mGlobalDate = findViewById(R.id.global_date);
        mGlobalDate.showTime(false);
        mGlobalDate.showDate(true);

        updateButtonsVisibility();
    }

    private void updateButtonsVisibility() {
        MainUIData mainUIData = MainUIData.instance(getContext());

        mIsSearchOrbEnabled = !mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_SEARCH);
        mIsAccountViewEnabled = mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS);
        mIsLanguageViewEnabled = mainUIData.isTopButtonEnabled(MainUIData.TOP_BUTTON_CHANGE_LANGUAGE);
        // The header has no time and date (the views stay hidden whatever the "global clock" option says)
        mIsGlobalClockEnabled = false;

        mSearchOrbView.setVisibility(mIsSearchOrbEnabled ? View.VISIBLE : View.GONE);
        updateSearchPillVisibility();
        mAccountView.setVisibility(mIsAccountViewEnabled ? View.VISIBLE : View.GONE);
        mLanguageView.setVisibility(mIsLanguageViewEnabled ? View.VISIBLE : View.GONE);
        mGlobalClock.setVisibility(mIsGlobalClockEnabled ? View.VISIBLE : View.GONE);
        mGlobalDate.setVisibility(mIsGlobalClockEnabled ? View.VISIBLE : View.GONE);

        // Show the right icon size and text at once (otherwise the icon changes size a moment after the app start)
        updateAccountIcon();
        Utils.postDelayed(this::updateAccountIcon, 1_000); // give a time to engine to fetch an updated icon url
        //updateAccountIcon();
        updateLanguageIcon();
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);

        if (visibility == View.VISIBLE) { // scroll grid up, scroll grid down
            applyPipParameters();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);

        if (hasWindowFocus) { // pip window closed, dialog closed
            applyPipParameters();
        }
    }

    @Override
    public void onAccountChanged(Account account) {
        updateAccountIcon();
    }

    private void applyPipParameters() {
        if (mExitPip != null) {
            int newVisibility = PlaybackPresenter.instance(getContext()).isRunningInBackground() ? mSearchVisibility : View.INVISIBLE;
            mExitPip.setVisibility(newVisibility);
            mPipTitle.setVisibility(newVisibility);

            if (newVisibility == View.VISIBLE) {
                Video video = PlaybackPresenter.instance(getContext()).getVideo();
                mPipTitle.setText(video != null ? String.format("%s - %s", video.getTitle(), video.getAuthor()) : "");
            }
        }
    }

    private void updateAccountIcon() {
        if (!mIsAccountViewEnabled) {
            return;
        }

        Account current = MediaServiceManager.instance().getSelectedAccount();

        if (current != null && current.getAvatarImageUrl() != null) {
            applyAccountOrbSize(false);
            loadIcon(mAccountView, current.getAvatarImageUrl(), false);
            String accountName = current.getName() != null ? current.getName() : current.getEmail();
            updateAccountName(accountName);
        } else {
            // Not signed in: the gray circle has the same size as the voice search button
            applyAccountOrbSize(true);
            // The text next to the icon invites to sign in
            updateAccountName(getContext().getString(R.string.dialog_add_account));
            Colors orbColors = mAccountView.getOrbColors();
            mAccountView.setOrbColors(new Colors(orbColors.color, orbColors.brightColor, ContextCompat.getColor(getContext(), R.color.orb_icon_color)));
            mAccountView.setOrbIcon(ContextCompat.getDrawable(getContext(), R.drawable.browse_title_account));
        }
    }

    /**
     * Focused profile: expanded sidebar - white "pill" over the whole row (avatar + name), like the sidebar items.<br/>
     * Collapsed sidebar (only the avatar is visible) - the same white plate/ring as the other orbs.<br/>
     * NOTE: the focus is taken by an inner view of the orb, so a global focus listener is used.
     */
    private void setupAccountFocus(SearchOrbView orb) {
        if (orb == null) {
            return;
        }

        getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus, newFocus) -> {
            if (newFocus != null && !isInside(newFocus, this)) {
                mFocusWasInSidebar = isInsideSidebar(newFocus);
            }

            boolean hadFocus = isInside(oldFocus, orb);
            boolean hasFocus = isInside(newFocus, orb);

            if (hasFocus != hadFocus) {
                onAccountFocusChanged(orb, hasFocus);
            }
        });
    }

    private static boolean isInside(View view, View parent) {
        while (view != null) {
            if (view == parent) {
                return true;
            }
            view = view.getParent() instanceof View ? (View) view.getParent() : null;
        }

        return false;
    }

    private void onAccountFocusChanged(SearchOrbView orb, boolean hasFocus) {
        com.liskovsoft.smartyoutubetv2.tv.presenter.IconHeaderItemPresenter.setTitleFocused(hasFocus);
        Colors current = orb.getOrbColors();

        // Default (not signed in) icon only: the avatar photo stays as is
        if (current.iconColor != Color.TRANSPARENT) {
            orb.setOrbIcon(ContextCompat.getDrawable(getContext(), hasFocus ? R.drawable.browse_title_account_filled : R.drawable.browse_title_account));
        }

        if (hasFocus) {
            boolean pill = mIsSidebarExpanded && mAccountGroup != null && mAccountName != null && mAccountName.getVisibility() == View.VISIBLE;

            if (pill) {
                mAccountGroup.setBackgroundResource(R.drawable.account_pill_bg);
                mAccountName.setTextColor(ContextCompat.getColor(getContext(), R.color.orb_focused_icon_color));

                // Default (not signed in) icon: dark outline on the plate that has the same color as the pill
                if (current.iconColor != Color.TRANSPARENT) {
                    mAccountNormalColors = current;
                    int plate = ContextCompat.getColor(getContext(), R.color.orb_focused_color);
                    orb.setOrbColors(new Colors(plate, plate, ContextCompat.getColor(getContext(), R.color.orb_focused_icon_color)));
                }
            } else {
                mAccountNormalColors = current;
                int plate = ContextCompat.getColor(getContext(), R.color.orb_focused_color);
                // Transparent icon color means the avatar photo (should not be tinted)
                int icon = current.iconColor == Color.TRANSPARENT ? Color.TRANSPARENT : ContextCompat.getColor(getContext(), R.color.orb_focused_icon_color);
                orb.setOrbColors(new Colors(plate, plate, icon));
                if (Build.VERSION.SDK_INT >= 23) {
                    orb.setForeground(ContextCompat.getDrawable(getContext(), R.drawable.orb_focus_ring));
                }
            }
        } else {
            if (mAccountGroup != null) {
                mAccountGroup.setBackground(null);
            }
            if (mAccountName != null) {
                mAccountName.setTextColor(Color.WHITE);
            }
            if (mAccountNormalColors != null) {
                int icon = current.iconColor == ContextCompat.getColor(getContext(), R.color.orb_focused_icon_color) ? mAccountNormalColors.iconColor : current.iconColor;
                orb.setOrbColors(new Colors(mAccountNormalColors.color, mAccountNormalColors.brightColor, icon));
                mAccountNormalColors = null;
            }
            if (Build.VERSION.SDK_INT >= 23) {
                orb.setForeground(null);
            }
        }
    }

    /**
     * Orbs aren't zoomed on focus, so the focus is shown by the white "plate" with the dark icon.
     */
    private void setupOrbFocus(SearchOrbView orb) {
        if (orb == null) {
            return;
        }

        final Colors[] normal = new Colors[1];

        orb.setOnFocusChangeListener((v, hasFocus) -> {
            com.liskovsoft.smartyoutubetv2.tv.presenter.IconHeaderItemPresenter.setTitleFocused(hasFocus);
            orb.setOrbIcon(ContextCompat.getDrawable(getContext(), hasFocus ? R.drawable.browse_title_voice_filled : R.drawable.browse_title_voice));
            Colors current = orb.getOrbColors();

            if (hasFocus) {
                normal[0] = current;
                int plate = ContextCompat.getColor(getContext(), R.color.orb_focused_color);
                int icon = ContextCompat.getColor(getContext(), R.color.orb_focused_icon_color);
                orb.setOrbColors(new Colors(plate, plate, icon));
            } else if (normal[0] != null) {
                int icon = current.iconColor == ContextCompat.getColor(getContext(), R.color.orb_focused_icon_color) ? normal[0].iconColor : current.iconColor;
                orb.setOrbColors(new Colors(normal[0].color, normal[0].brightColor, icon));
                normal[0] = null;
            }

            if (Build.VERSION.SDK_INT >= 23) {
                orb.setForeground(hasFocus ? ContextCompat.getDrawable(getContext(), R.drawable.orb_focus_ring) : null);
            }
        });
    }

    /**
     * The orb size is fixed by the dimension shared by all orbs. Change it for the single view.
     */
    private void setOrbSize(SearchOrbView orb, int sizePx) {
        ViewGroup.LayoutParams params = orb.getLayoutParams();
        params.width = sizePx;
        params.height = sizePx;
        orb.setLayoutParams(params);

        // First child is the orb background
        View background = orb.getChildCount() > 0 ? orb.getChildAt(0) : null;
        if (background != null && background.getLayoutParams() != null) {
            background.getLayoutParams().width = sizePx;
            background.getLayoutParams().height = sizePx;
            background.requestLayout();
        }
    }

    /**
     * The avatar is 28dp, the gray circle (not signed in) is as big as the other orbs.<br/>
     * The circle center and the start of the account name stay at the same places.
     */
    private void applyAccountOrbSize(boolean defaultIcon) {
        if (mAccountView == null || mAccountName == null) {
            return;
        }

        Resources res = getResources();
        int orbSize = res.getDimensionPixelSize(defaultIcon ? R.dimen.lb_search_orb_size : R.dimen.title_account_orb_size);
        int center = res.getDimensionPixelSize(R.dimen.title_account_orb_center);
        int nameStart = res.getDimensionPixelSize(R.dimen.title_account_name_start);

        setOrbSize(mAccountView, orbSize);
        mIconWidth = orbSize; // the avatar is loaded at the size of the circle
        mIconHeight = orbSize;

        // NOTE: setLayoutParams is needed to resolve the new start margin (otherwise the old left margin is used)
        if (mAccountView.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) mAccountView.getLayoutParams();
            params.setMarginStart(center - orbSize / 2);
            mAccountView.setLayoutParams(params);
        }
        if (mAccountName.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) mAccountName.getLayoutParams();
            params.setMarginStart(nameStart - center - orbSize / 2);
            mAccountName.setLayoutParams(params);
        }
    }

    private void updateAccountName(String name) {
        mAccountNameText = name;

        if (mAccountName != null) {
            mAccountName.setText(name);
            mAccountName.setVisibility(name != null && mIsAccountViewEnabled && mIsSidebarExpanded ? View.VISIBLE : View.GONE);
        }
    }

    /**
     * Expanded sidebar: avatar + name, mic and search start at the content edge.<br/>
     * Collapsed sidebar (icons only): the account name is hidden and mic and search move to the left.
     */
    public void setSidebarExpanded(boolean expanded) {
        mIsSidebarExpanded = expanded;

        applySidebarState();
    }

    private void applySidebarState() {
        if (mAccountGroup == null) {
            return;
        }

        int width = getResources().getDimensionPixelSize(mIsSidebarExpanded ? R.dimen.title_account_group_width : R.dimen.lb_browse_rail_width);
        ViewGroup.LayoutParams params = mAccountGroup.getLayoutParams();
        if (params != null && params.width != width) {
            params.width = width;
            mAccountGroup.setLayoutParams(params);
        }

        updateAccountName(mAccountNameText);
    }

    private void updateLanguageIcon() {
        if (!mIsLanguageViewEnabled) {
            return;
        }

        // Use delay to fix icon initialization on app boot
        Utils.postDelayed(() -> {
            Locale locale = LocaleUtility.getCurrentLocale(getContext());
            loadIcon(mLanguageView, Utils.getCountryFlagUrl(locale.getCountry()), true); // flag server could be down
            TooltipCompatHandler.setTooltipText(mLanguageView, String.format("%s (%s)", locale.getDisplayCountry(), locale.getDisplayLanguage()));
        }, 100);
    }

    private void loadIcon(SearchOrbView view, String url, boolean useCache) {
        if (view == null) {
            return;
        }

        // The view with GONE visibility has zero width and height
        if (view.getWidth() <= 0 || view.getHeight() <= 0) {
            Utils.postDelayed(() -> loadIcon(view, url, useCache), 500);
            return;
        }

        Context context = view.getContext();

        if (context instanceof Activity && !Utils.checkActivity((Activity) context)) {
            return;
        }

        // Size of the view might increase after icon change (bug on some firmwares). So, it's better to cache initial values.
        if (mIconWidth == 0 || mIconHeight == 0) {
            mIconWidth = view.getWidth();
            mIconHeight = view.getHeight();
        }

        try {
            loadIcon(context, view, url, mIconWidth, mIconHeight, useCache);
        } catch (ExceptionInInitializerError e) {
            // Glide Kivi error
            e.printStackTrace();
        }
    }

    private static void loadIcon(Context context, SearchOrbView view, String url, int iconWidth, int iconHeight, boolean useCache) {
        Glide.with(context)
                .load(url)
                .apply(ViewUtil.glideOptions())
                .diskCacheStrategy(useCache ? DiskCacheStrategy.ALL : DiskCacheStrategy.NONE)
                .circleCrop() // resize image
                .into(new SimpleTarget<Drawable>(iconWidth, iconHeight) {
                    @Override
                    public void onResourceReady(@NonNull Drawable resource, @Nullable Transition<? super Drawable> transition) {
                        Colors orbColors = view.getOrbColors();
                        view.setOrbColors(new Colors(orbColors.color, orbColors.brightColor, Color.TRANSPARENT));
                        view.setOrbIcon(resource);
                    }
                });
    }

    @Override
    public void onDataChange() {
        try {
            updateButtonsVisibility();
            updateComponentsVisibility(mFlags);
        } catch (IllegalStateException e) {
            // Fragment BrowseFragment has not been attached yet.
            e.printStackTrace();
        }
    }
}
