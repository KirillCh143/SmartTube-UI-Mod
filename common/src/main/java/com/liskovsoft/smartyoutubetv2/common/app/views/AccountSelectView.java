package com.liskovsoft.smartyoutubetv2.common.app.views;

import com.liskovsoft.mediaserviceinterfaces.oauth.Account;

import java.util.List;

public interface AccountSelectView {
    /**
     * (Re)build the list of the profiles. The "add account" tile is always appended by the view.
     */
    void showAccounts(List<Account> accounts);
    void close();
}
