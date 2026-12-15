package com.liskovsoft.smartyoutubetv2.tv.ui.signin;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * "Add Google account" screen: QR code in the rounded frame, the activation page and the code.
 */
public class SignInFragment extends Fragment implements SignInView {
    private static final String TAG = SignInFragment.class.getSimpleName();
    private SignInPresenter mSignInPresenter;
    private String mFullSignInUrl;
    private ImageView mQrView;
    private TextView mUrlView;
    private TextView mCodeView;
    private View mScanView;
    private View mEnterCodeView;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mSignInPresenter = SignInPresenter.instance(getContext());
        mSignInPresenter.setView(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_signin, container, false);

        mQrView = root.findViewById(R.id.signin_qr);
        mUrlView = root.findViewById(R.id.signin_url);
        mCodeView = root.findViewById(R.id.signin_code);
        mScanView = root.findViewById(R.id.signin_scan);
        mEnterCodeView = root.findViewById(R.id.signin_enter_code);

        View browser = root.findViewById(R.id.signin_browser);
        browser.setOnClickListener(v -> {
            if (mFullSignInUrl != null) {
                Utils.openLinkExt(getContext(), mFullSignInUrl);
            }
        });
        root.findViewById(R.id.signin_cancel).setOnClickListener(v -> mSignInPresenter.onActionClicked());
        browser.requestFocus();

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mSignInPresenter.onViewInitialized();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mSignInPresenter.onViewDestroyed();
    }

    @Override
    public void showCode(String userCode, String signInUrl) {
        showCode(userCode, signInUrl, null);
    }

    @Override
    public void showCode(String userCode, String signInUrl, String fullSignInUrl) {
        if (getContext() == null || mCodeView == null || TextUtils.isEmpty(userCode)) {
            return;
        }

        mCodeView.setText(userCode);

        boolean hasUrl = !TextUtils.isEmpty(signInUrl);
        mUrlView.setText(hasUrl ? signInUrl.replaceFirst("^https?://", "") : "");
        mUrlView.setVisibility(hasUrl ? View.VISIBLE : View.GONE);
        mScanView.setVisibility(hasUrl ? View.VISIBLE : View.GONE);
        mEnterCodeView.setVisibility(hasUrl ? View.VISIBLE : View.GONE);

        mFullSignInUrl = fullSignInUrl != null ? fullSignInUrl : signInUrl;

        if (TextUtils.isEmpty(mFullSignInUrl)) {
            return;
        }

        Glide.with(this)
                .load(Utils.toQrCodeLink(mFullSignInUrl))
                .placeholder(R.drawable.activate_account_qrcode)
                .apply(ViewUtil.glideOptions())
                .error(R.drawable.activate_account_qrcode)
                .listener(mErrorListener)
                .into(mQrView);
    }

    @Override
    public void close() {
        if (getActivity() != null) {
            getActivity().finish();
        }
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
