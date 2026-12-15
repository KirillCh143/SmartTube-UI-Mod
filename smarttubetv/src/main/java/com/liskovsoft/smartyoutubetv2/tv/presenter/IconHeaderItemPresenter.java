package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.PageRow;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.RowHeaderPresenter;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class IconHeaderItemPresenter extends RowHeaderPresenter {
    private static final String TAG = IconHeaderItemPresenter.class.getSimpleName();
    private float mUnselectedAlpha;
    private final int mResId;
    private final String mIconUrl;
    private Drawable mDefaultIcon;
    // Header of the page that is shown now. Its icon stays filled when the focus is moved to the content.
    private static String sCurrentHeader;
    private static final java.util.Set<View> sItemViews = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /**
     * Focus is in the title bar (profile, search): no page icon should look current.
     * When the focus leaves, the current page icon is restored.
     */
    public static void setTitleFocused(boolean focused) {
        for (View itemView : sItemViews) {
            itemView.setSelected(!focused && sCurrentHeader != null && sCurrentHeader.equals(itemView.getTag()));
        }
    }

    public IconHeaderItemPresenter(int resId, String iconUrl) {
        mResId = resId;
        mIconUrl = iconUrl;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup viewGroup) {
        mUnselectedAlpha = viewGroup.getResources()
                .getFraction(R.fraction.lb_browse_header_unselect_alpha, 1, 1);
        LayoutInflater inflater = (LayoutInflater) viewGroup.getContext()
                .getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        mDefaultIcon = new ColorDrawable(ContextCompat.getColor(viewGroup.getContext(), R.color.lb_grey));

        View view = inflater.inflate(R.layout.icon_header_item, null);
        // Item "pill": fixed size and start margin, so the icon stays in the collapsed icon column
        view.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                viewGroup.getResources().getDimensionPixelSize(R.dimen.browse_header_item_height)));
        view.setAlpha(1f); // No dimming: unselected items are pure white, the focused one is black on white

        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(Presenter.ViewHolder viewHolder, Object item) {
        HeaderItem headerItem;

        if (item instanceof PageRow) {
            headerItem = ((PageRow) item).getHeaderItem();
        } else {
            headerItem = ((ListRow) item).getHeaderItem();
        }

        View rootView = viewHolder.view;
        rootView.setFocusable(true);

        final String name = String.valueOf(headerItem.getName());
        rootView.setTag(name);
        sItemViews.add(rootView);
        if (sCurrentHeader == null) {
            // The first page is the current one on start
            sCurrentHeader = name;
        }
        rootView.setSelected(name.equals(sCurrentHeader));
        rootView.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                sCurrentHeader = name;

                for (View itemView : sItemViews) {
                    itemView.setSelected(name.equals(itemView.getTag()));
                }
            }
        });

        ImageView iconView = rootView.findViewById(R.id.header_icon);
        if (iconView != null) {
            if (mIconUrl != null) {
                Glide.with(rootView.getContext())
                        .load(mIconUrl)
                        .apply(ViewUtil.glideCachedOptions().error(mDefaultIcon))
                        .listener(mErrorListener)
                        .into(iconView);

                //ViewUtil.makeMonochrome(iconView);
            } else {
                Drawable icon = mResId > 0 ? ContextCompat.getDrawable(rootView.getContext(), mResId) : mDefaultIcon;
                iconView.setImageDrawable(withFilledState(iconView, icon));
            }
        }

        TextView label = rootView.findViewById(R.id.header_label);
        if (label != null) {
            label.setText(headerItem.getName());
        }
    }

    /**
     * Use the filled version of the icon (if any) when the item is selected (focused)
     */
    private Drawable withFilledState(ImageView iconView, Drawable outline) {
        if (mResId <= 0) {
            return outline;
        }

        Context context = iconView.getContext();
        String name = context.getResources().getResourceEntryName(mResId);
        int filledId = context.getResources().getIdentifier(name + "_filled", "drawable", context.getPackageName());

        if (filledId == 0) {
            return outline;
        }

        StateListDrawable states = new StateListDrawable();
        // Filled icon: the item is focused or it is the current (selected) page
        states.addState(new int[]{android.R.attr.state_focused}, ContextCompat.getDrawable(context, filledId));
        states.addState(new int[]{android.R.attr.state_selected}, ContextCompat.getDrawable(context, filledId));
        states.addState(new int[]{}, outline);

        // Multiply: white icons get the tint color
        int defaultColor = ContextCompat.getColorStateList(context, R.color.header_content_color).getDefaultColor();
        final int focusedColor = ContextCompat.getColorStateList(context, R.color.header_content_color)
                .getColorForState(new int[]{android.R.attr.state_focused}, defaultColor);
        iconView.setImageTintMode(PorterDuff.Mode.MULTIPLY);
        iconView.setImageTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{focusedColor, defaultColor}));

        return states;
    }

    @Override
    public void onUnbindViewHolder(Presenter.ViewHolder viewHolder) {
        // NOP
    }

    // TODO: This is a temporary fix. Remove me when leanback onCreateViewHolder no longer sets the
    // mUnselectAlpha, and also assumes the xml inflation will return a RowHeaderView.
    @Override
    protected void onSelectLevelChanged(RowHeaderPresenter.ViewHolder holder) {
        holder.view.setAlpha(1f);
    }

    private final RequestListener<Drawable> mErrorListener = new RequestListener<Drawable>() {
        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
            Log.e(TAG, "Glide load failed: " + e);
            return false;
        }

        @Override
        public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
            return false;
        }
    };
}
