package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import android.annotation.SuppressLint;
import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.ServiceManager;
import com.liskovsoft.mediaserviceinterfaces.SignInService;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AccountSelectView;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.AccountsData;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.Collections;
import java.util.List;

/**
 * The profiles screen: all signed accounts, "add account" and "continue as guest".
 */
public class AccountSelectionPresenter extends BasePresenter<AccountSelectView> {
    private static final String TAG = AccountSelectionPresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static AccountSelectionPresenter sInstance;
    private final SignInService mSignInService;

    public AccountSelectionPresenter(Context context) {
        super(context);
        ServiceManager service = YouTubeServiceManager.instance();
        mSignInService = service.getSignInService();
    }

    public static AccountSelectionPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new AccountSelectionPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public void unhold() {
        sInstance = null;
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();
        refresh();
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        unhold();
    }

    /**
     * Show the screen on the app start (if the user wants it).
     */
    public void show() {
        show(false);
    }

    public void show(boolean force) {
        if (!force) {
            AccountsData data = AccountsData.instance(getContext());
            List<Account> accounts = getAccounts();

            // user don't want to see the selection screen or there is nothing to select
            if (!data.isSelectAccountOnBootEnabled() || accounts.isEmpty()) {
                return;
            }
        }

        if (getView() != null) {
            // The screen exists: the list could be changed (e.g. after sign in)
            refresh();
        }

        // Start it even if it exists: it could stay in the background (its own task), then nothing would be shown.
        // Skipped by the view manager when the screen is already on top.
        getViewManager().startView(AccountSelectView.class);
    }

    public List<Account> getAccounts() {
        List<Account> accounts = mSignInService.getAccounts();
        return accounts != null ? accounts : Collections.emptyList();
    }

    public void refresh() {
        if (getView() != null) {
            getView().showAccounts(getAccounts());
        }
    }

    public void onAccountClicked(Account account) {
        selectAccount(account);
        close();
    }

    /**
     * Turn the account off (doesn't sign out)
     */
    public void onGuestClicked() {
        selectAccount(null);
        close();
    }

    public void onAddAccountClicked() {
        YTSignInPresenter.instance(getContext()).start();
    }

    public boolean hasPassword(Account account) {
        return account != null && AccountsData.instance(getContext()).getAccountPassword(account.getName()) != null;
    }

    /**
     * @param onDone called when the password dialog is closed (the state of the account could be changed)
     */
    public void onProtectClicked(Account account, Runnable onDone) {
        if (account == null || account.getName() == null) {
            return;
        }

        if (hasPassword(account)) {
            showRemovePasswordDialog(account, onDone);
        } else {
            showAddPasswordDialog(account, onDone);
        }
    }

    public void onSignOutClicked(Account account) {
        if (account == null) {
            return;
        }

        AppDialogUtil.showConfirmationDialog(
                getContext(), getContext().getString(R.string.dialog_remove_account), () -> {
                    mSignInService.removeAccount(account);
                    BrowsePresenter.instance(getContext()).refresh(false);
                    refresh();
                    MessageHelpers.showMessage(getContext(), R.string.msg_done);
                });
    }

    public void selectAccount(Account account) {
        mSignInService.selectAccount(account);
        Utils.updateChannels(getContext());

        // Account history might be turned off (common issue).
        GeneralData generalData = GeneralData.instance(getContext());
        int historyState = generalData.getHistoryState();
        if (historyState != GeneralData.HISTORY_AUTO) {
            MediaServiceManager.instance().enableHistory(historyState != GeneralData.HISTORY_DISABLED);
        }
    }

    private void close() {
        if (getView() != null) {
            getView().close();
        }
    }

    private void showAddPasswordDialog(Account account, Runnable onDone) {
        SimpleEditDialog.showPassword(
                getContext(),
                getContext().getString(R.string.enter_account_password),
                null,
                newValue -> {
                    AccountsData.instance(getContext()).setAccountPassword(account.getName(), newValue);
                    BrowsePresenter.instance(getContext()).updateSections();
                    return true;
                },
                onDone);
    }

    private void showRemovePasswordDialog(Account account, Runnable onDone) {
        String password = AccountsData.instance(getContext()).getAccountPassword(account.getName());

        if (password == null) {
            return;
        }

        SimpleEditDialog.showPassword(
                getContext(),
                getContext().getString(R.string.enter_account_password),
                null,
                newValue -> {
                    if (Utils.passwordMatch(password, newValue)) {
                        AccountsData.instance(getContext()).setAccountPassword(account.getName(), null);
                        BrowsePresenter.instance(getContext()).updateSections();
                        return true;
                    }
                    return false;
                },
                onDone);
    }
}
