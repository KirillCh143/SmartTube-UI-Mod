package com.liskovsoft.smartyoutubetv2.tv.ui.accounts;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

public class AccountSelectActivity extends LeanbackActivity {
    private static final int CONTAINER_ID = android.R.id.content;
    private AccountSelectFragment mFragment;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null) {
            mFragment = new AccountSelectFragment();
            getSupportFragmentManager().beginTransaction().replace(CONTAINER_ID, mFragment).commit();
        } else {
            mFragment = (AccountSelectFragment) getSupportFragmentManager().findFragmentById(CONTAINER_ID);
        }
    }

    @Override
    public void onBackPressed() {
        // The account settings panel is open: the first "back" only closes it
        if (mFragment != null && mFragment.onBackPressed()) {
            return;
        }

        super.onBackPressed();
    }

    @Override
    public void finish() {
        super.finish();

        finishReally();
    }
}
