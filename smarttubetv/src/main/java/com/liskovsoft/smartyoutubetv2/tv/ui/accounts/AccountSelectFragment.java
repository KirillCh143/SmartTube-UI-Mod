package com.liskovsoft.smartyoutubetv2.tv.ui.accounts;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver.OnGlobalFocusChangeListener;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AccountSelectView;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * The profiles screen: avatars of the signed accounts, the "add account" tile and the "continue as guest" button.<br/>
 * The gear under the focused profile opens the side panel with the account settings.
 */
public class AccountSelectFragment extends Fragment implements AccountSelectView {
    private static final float FOCUSED_SCALE = 1.16f;
    private static final int[] LETTER_COLORS = {0xFF5C6BC0, 0xFF4A4A82, 0xFF26A69A, 0xFF8D6E63, 0xFFAB47BC, 0xFF5C8DB8};
    private AccountSelectionPresenter mPresenter;
    private View mRoot;
    private RecyclerView mList;
    private AccountAdapter mAdapter;
    private View mGuest;
    private View mScrim;
    private View mPanelProtect;
    private TextView mPanelProtectText;
    private Account mPanelAccount;
    private boolean mInitialFocusDone;
    private final OnGlobalFocusChangeListener mFocusListener = (oldFocus, newFocus) -> updateActiveTiles();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mPresenter = AccountSelectionPresenter.instance(getContext());
        mPresenter.setView(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        mRoot = inflater.inflate(R.layout.fragment_account_select, container, false);

        mList = mRoot.findViewById(R.id.account_list);
        mList.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        mList.setItemAnimator(null);
        mList.setFocusable(false);
        mAdapter = new AccountAdapter();
        mList.setAdapter(mAdapter);
        mList.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> centerTiles());

        mGuest = mRoot.findViewById(R.id.account_guest);
        mGuest.setOnClickListener(v -> mPresenter.onGuestClicked());

        mScrim = mRoot.findViewById(R.id.account_scrim);
        mPanelProtect = mRoot.findViewById(R.id.panel_protect);
        mPanelProtectText = mRoot.findViewById(R.id.panel_protect_text);
        mPanelProtect.setOnClickListener(v -> mPresenter.onProtectClicked(mPanelAccount, this::updatePanelProtect));
        mRoot.findViewById(R.id.panel_sign_out).setOnClickListener(v -> mPresenter.onSignOutClicked(mPanelAccount));

        return mRoot;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        view.getViewTreeObserver().addOnGlobalFocusChangeListener(mFocusListener);
        mPresenter.onViewInitialized();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        if (mRoot != null) {
            mRoot.getViewTreeObserver().removeOnGlobalFocusChangeListener(mFocusListener);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mPresenter.onViewDestroyed();
    }

    @Override
    public void showAccounts(List<Account> accounts) {
        if (mAdapter == null) {
            return;
        }

        mAdapter.setAccounts(accounts);
        centerTiles();

        if (mPanelAccount != null && findAccount(accounts, mPanelAccount) == null) {
            // The account is signed out
            closePanel(false);
            mInitialFocusDone = false;
        }

        if (!mInitialFocusDone && mScrim.getVisibility() != View.VISIBLE) {
            mInitialFocusDone = true;
            mList.post(this::focusInitial);
        }
    }

    @Override
    public void close() {
        if (getActivity() != null) {
            getActivity().finish();
        }
    }

    /**
     * @return true if the event is consumed
     */
    public boolean onBackPressed() {
        if (mScrim != null && mScrim.getVisibility() == View.VISIBLE) {
            closePanel(true);
            return true;
        }

        return false;
    }

    /**
     * The tiles are always in the center of the screen. When they don't fit, the list starts at the usual edge and scrolls.
     */
    private void centerTiles() {
        if (mList == null || mAdapter == null || mList.getWidth() == 0) {
            return;
        }

        float density = mList.getResources().getDisplayMetrics().density;
        int minPadding = (int) (34 * density);
        int content = (int) (mAdapter.getItemCount() * 175 * density);
        int side = Math.max(minPadding, (mList.getWidth() - content) / 2);

        if (mList.getPaddingLeft() != side) {
            mList.setPadding(side, mList.getPaddingTop(), side, mList.getPaddingBottom());
        }
    }

    private void focusInitial() {
        if (mAdapter == null || !isAdded()) {
            return;
        }

        int position = mAdapter.getSelectedPosition();

        if (position == -1) {
            // 'No account' is the current choice
            if (mAdapter.getItemCount() > 1) {
                mGuest.requestFocus();
                return;
            }

            position = 0;
        }

        focusAvatar(position);
    }

    private void focusAvatar(int position) {
        RecyclerView.ViewHolder holder = mList.findViewHolderForAdapterPosition(position);

        if (holder != null) {
            holder.itemView.findViewById(R.id.account_avatar).requestFocus();
        } else {
            mList.scrollToPosition(position);
            mList.post(() -> {
                RecyclerView.ViewHolder h = mList.findViewHolderForAdapterPosition(position);
                if (h != null) {
                    h.itemView.findViewById(R.id.account_avatar).requestFocus();
                }
            });
        }
    }

    /**
     * Handle and the gear are visible only under the tile that has the focus (the avatar or the gear)
     */
    private void updateActiveTiles() {
        // The panel is open: the focus is in the panel, the tile stays as it was
        if (mList == null || (mScrim != null && mScrim.getVisibility() == View.VISIBLE)) {
            return;
        }

        for (int i = 0; i < mList.getChildCount(); i++) {
            RecyclerView.ViewHolder holder = mList.getChildViewHolder(mList.getChildAt(i));

            if (holder instanceof TileHolder) {
                ((TileHolder) holder).setActive(holder.itemView.hasFocus());
            }
        }
    }

    private void openPanel(Account account, View origin) {
        mPanelAccount = account;
        mPanelOrigin = origin;

        TextView name = mRoot.findViewById(R.id.panel_name);
        TextView email = mRoot.findViewById(R.id.panel_email);
        name.setText(getName(account));
        email.setText(account.getEmail() != null ? account.getEmail() : "");
        email.setVisibility(account.getEmail() != null ? View.VISIBLE : View.GONE);
        bindAvatar(account, mRoot.findViewById(R.id.panel_avatar), mRoot.findViewById(R.id.panel_letter));
        updatePanelProtect();

        mList.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        mGuest.setFocusable(false);
        mScrim.setVisibility(View.VISIBLE);
        mPanelProtect.requestFocus();
    }

    private View mPanelOrigin;

    private void closePanel(boolean restoreFocus) {
        mList.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        mGuest.setFocusable(true);

        // The focus goes back to the gear first (while the panel is still "open" the tile keeps its gear visible)
        if (restoreFocus && mPanelOrigin != null) {
            mPanelOrigin.requestFocus();
        }

        mScrim.setVisibility(View.GONE);
        mPanelAccount = null;
        mPanelOrigin = null;
        updateActiveTiles();
    }

    private void updatePanelProtect() {
        if (mPanelAccount == null || mPanelProtectText == null) {
            return;
        }

        mPanelProtectText.setText(mPresenter.hasPassword(mPanelAccount) ? R.string.account_remove_password : R.string.protect_account_with_password);
    }

    private static Account findAccount(List<Account> accounts, Account account) {
        for (Account item : accounts) {
            if (item.getId() == account.getId() && TextUtils.equals(item.getName(), account.getName())) {
                return item;
            }
        }

        return null;
    }

    private static String getName(Account account) {
        return account.getName() != null ? account.getName() : account.getEmail();
    }

    /**
     * Avatar from the network. Without the picture: the colored circle with the first letter.
     */
    private void bindAvatar(Account account, ImageView avatar, TextView letter) {
        String name = getName(account);
        String text = !TextUtils.isEmpty(name) ? name.substring(0, 1).toUpperCase() : "?";

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(LETTER_COLORS[Math.abs((name != null ? name : "").hashCode()) % LETTER_COLORS.length]);
        avatar.setImageDrawable(circle);

        if (TextUtils.isEmpty(account.getAvatarImageUrl())) {
            letter.setText(text);
            letter.setVisibility(View.VISIBLE);
            return;
        }

        letter.setVisibility(View.GONE);

        Glide.with(avatar.getContext())
                .load(account.getAvatarImageUrl())
                .apply(RequestOptions.circleCropTransform())
                .placeholder(circle)
                .into(avatar);
    }

    private static class TileHolder extends RecyclerView.ViewHolder {
        final View avatarHolder;
        final ImageView avatar;
        final TextView letter;
        final View ring;
        final TextView name;
        final TextView handle;
        final View gear;
        Account account;

        TileHolder(@NonNull View itemView) {
            super(itemView);
            avatarHolder = itemView.findViewById(R.id.account_avatar_holder);
            avatar = itemView.findViewById(R.id.account_avatar);
            letter = itemView.findViewById(R.id.account_letter);
            ring = itemView.findViewById(R.id.account_ring);
            name = itemView.findViewById(R.id.account_name);
            handle = itemView.findViewById(R.id.account_handle);
            gear = itemView.findViewById(R.id.account_gear);
        }

        void setActive(boolean active) {
            // The add tile has no handle and gear
            boolean visible = active && account != null;
            handle.setVisibility(visible && !TextUtils.isEmpty(handle.getText()) ? View.VISIBLE : View.INVISIBLE);
            gear.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private class AccountAdapter extends RecyclerView.Adapter<TileHolder> {
        private final List<Account> mAccounts = new ArrayList<>();

        void setAccounts(List<Account> accounts) {
            mAccounts.clear();
            mAccounts.addAll(accounts);
            notifyDataSetChanged();
        }

        int getSelectedPosition() {
            for (int i = 0; i < mAccounts.size(); i++) {
                if (mAccounts.get(i).isSelected()) {
                    return i;
                }
            }

            return -1;
        }

        @Override
        public int getItemCount() {
            // + the "add account" tile
            return mAccounts.size() + 1;
        }

        @NonNull
        @Override
        public TileHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new TileHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_account, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull TileHolder holder, int position) {
            Account account = position < mAccounts.size() ? mAccounts.get(position) : null;
            holder.account = account;

            holder.avatar.setOnFocusChangeListener((v, hasFocus) -> {
                holder.ring.setActivated(hasFocus);
                float scale = hasFocus ? FOCUSED_SCALE : 1f;
                holder.avatarHolder.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
            });
            // The focused avatar grows down a bit more than up (the pivot is closer to the name)
            int size = holder.avatarHolder.getLayoutParams().height;
            holder.avatarHolder.setPivotX(size / 2f);
            holder.avatarHolder.setPivotY(size * 0.8f);
            holder.avatarHolder.setScaleX(holder.avatar.hasFocus() ? FOCUSED_SCALE : 1f);
            holder.avatarHolder.setScaleY(holder.avatar.hasFocus() ? FOCUSED_SCALE : 1f);

            if (account == null) {
                holder.avatar.setImageResource(R.drawable.account_add_avatar);
                holder.letter.setVisibility(View.GONE);
                holder.ring.setSelected(false);
                holder.name.setText(R.string.account_add);
                holder.handle.setText("");
                holder.avatar.setOnClickListener(v -> mPresenter.onAddAccountClicked());
                holder.gear.setOnClickListener(null);
            } else {
                bindAvatar(account, holder.avatar, holder.letter);
                holder.ring.setSelected(account.isSelected());
                holder.name.setText(getName(account));
                holder.handle.setText(account.getEmail() != null ? account.getEmail() : "");
                holder.avatar.setOnClickListener(v -> mPresenter.onAccountClicked(account));
                holder.gear.setOnClickListener(v -> openPanel(account, v));
            }

            holder.setActive(holder.itemView.hasFocus());
        }
    }
}
