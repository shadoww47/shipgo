package com.reyanshraw.shipgo;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/** GitHub sign-in: web (OAuth), device code, personal token, or GitHub CLI in Termux. */
public class AccountFragment extends Fragment {
    private View signedOut;
    private View signedIn;
    private View codeCard;
    private TextView who;
    private TextView method;
    private TextView codeText;
    private TextView progress;
    private GitHubAuth.Cancel deviceCancel;
    private String deviceUri;

    private final GitHubAuth.Callback callback = new GitHubAuth.Callback() {
        @Override public void onProgress(String message) { setProgress(message); }
        @Override public void onDone(String login) {
            if (!isAdded()) return;
            setProgress("");
            codeCard.setVisibility(View.GONE);
            Util.toast(requireContext(), getString(R.string.login_ok, login));
            refresh();
        }
        @Override public void onError(String message) {
            if (!isAdded()) return;
            setProgress("");
            codeCard.setVisibility(View.GONE);
            Dialogs.message(requireContext(), getString(R.string.login_failed), message);
            refresh();
        }
    };

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup p, @Nullable Bundle s) {
        View v = inf.inflate(R.layout.fragment_account, p, false);
        signedOut = v.findViewById(R.id.acc_signed_out);
        signedIn = v.findViewById(R.id.acc_signed_in);
        codeCard = v.findViewById(R.id.acc_code_card);
        who = v.findViewById(R.id.acc_who);
        method = v.findViewById(R.id.acc_method);
        codeText = v.findViewById(R.id.acc_code);
        progress = v.findViewById(R.id.acc_progress);

        v.findViewById(R.id.acc_web).setOnClickListener(b -> webLogin());
        v.findViewById(R.id.acc_device).setOnClickListener(b -> deviceLogin());
        v.findViewById(R.id.acc_token).setOnClickListener(b -> tokenLogin());
        v.findViewById(R.id.acc_cli).setOnClickListener(b -> cliLogin());
        v.findViewById(R.id.acc_cli_check).setOnClickListener(b -> cliCheck());
        v.findViewById(R.id.acc_sync).setOnClickListener(b -> sync());
        v.findViewById(R.id.acc_logout).setOnClickListener(b -> logout());
        v.findViewById(R.id.acc_code_copy).setOnClickListener(b -> {
            Util.copy(requireContext(), "GitHub code", codeText.getText().toString());
            Util.toast(requireContext(), getString(R.string.copied));
        });
        v.findViewById(R.id.acc_code_open).setOnClickListener(b -> {
            if (deviceUri != null) Util.openUrl(requireContext(), deviceUri);
        });
        v.findViewById(R.id.acc_code_cancel).setOnClickListener(b -> {
            if (deviceCancel != null) deviceCancel.cancelled = true;
            codeCard.setVisibility(View.GONE);
            setProgress("");
        });
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (deviceCancel != null) deviceCancel.cancelled = true;
    }

    private void refresh() {
        if (!isAdded()) return;
        Prefs p = new Prefs(requireContext());
        boolean in = !p.loginName().isEmpty();
        AccountExtras.build(this, (android.widget.LinearLayout) requireView().findViewById(R.id.acc_more));
        signedIn.setVisibility(in ? View.VISIBLE : View.GONE);
        signedOut.setVisibility(in ? View.GONE : View.VISIBLE);
        if (in) {
            who.setText("@" + p.loginName());
            String m = p.loginMethod();
            method.setText(getString(R.string.signed_in_via, methodLabel(m)));
            // Only token-based methods can be re-synced; CLI login lives in Termux itself.
            requireView().findViewById(R.id.acc_sync).setVisibility("cli".equals(m) ? View.GONE : View.VISIBLE);
        }
    }

    private String methodLabel(String m) {
        switch (m) {
            case "oauth": return getString(R.string.m_web);
            case "device": return getString(R.string.m_device);
            case "pat": return getString(R.string.m_token);
            default: return getString(R.string.m_cli);
        }
    }

    private void setProgress(String s) {
        if (progress != null) {
            progress.setText(s);
            progress.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private boolean needClientId() {
        if (!new Prefs(requireContext()).clientId().isEmpty()) return false;
        Dialogs.confirm(requireContext(), getString(R.string.client_id_title), getString(R.string.err_no_client_id),
                getString(R.string.open_settings), () -> ((MainActivity) requireActivity()).selectTab(R.id.nav_settings));
        return true;
    }

    private void webLogin() {
        if (needClientId()) return;
        if (!GitHubAuth.startWebFlow(requireContext())) Util.toast(requireContext(), getString(R.string.err_unknown));
    }

    private void deviceLogin() {
        if (needClientId()) return;
        setProgress(getString(R.string.progress_waiting_code));
        deviceCancel = GitHubAuth.startDeviceFlow(requireContext(), (code, uri) -> {
            if (!isAdded()) return;
            deviceUri = uri;
            codeText.setText(code);
            codeCard.setVisibility(View.VISIBLE);
            setProgress(getString(R.string.progress_waiting_auth));
            Util.copy(requireContext(), "GitHub code", code);
            Util.openUrl(requireContext(), uri);
        }, callback);
    }

    private void tokenLogin() {
        Dialogs.input(requireContext(), getString(R.string.m_token), getString(R.string.hint_token), false, true, token -> {
            setProgress(getString(R.string.progress_verifying));
            GitHubAuth.loginWithToken(requireContext(), token, callback);
        });
    }

    private void cliLogin() {
        final Context c = requireContext();
        if (!TermuxBridge.isTermuxInstalled(c)) {
            Dialogs.message(c, getString(R.string.termux_missing_title), getString(R.string.err_termux_missing));
            return;
        }
        ((MainActivity) requireActivity()).withTermuxPermission(() -> {
            try {
                TermuxBridge.openSession(c, "login-cli.sh");
                Util.toast(c, getString(R.string.cli_login_started));
            } catch (Exception e) {
                Util.toast(c, getString(R.string.err_termux_start) + " " + e.getMessage());
            }
        });
    }

    private void cliCheck() {
        final Context c = requireContext();
        ((MainActivity) requireActivity()).withTermuxPermission(() -> {
            try {
                setProgress(getString(R.string.progress_verifying));
                TermuxBridge.run(c, TermuxBridge.script(c, "whoami.sh", TermuxBridge.HOME), new TermuxBridge.Listener() {
                    @Override public void onOutput(String chunk) { }
                    @Override public void onFinished(int exitCode, String out) {
                        if (!isAdded()) return;
                        setProgress("");
                        String o = Util.stripAnsi(out);
                        int i = o.indexOf("@@LOGIN@@");
                        if (i >= 0) {
                            String name = o.substring(i + 9).trim().split("\\s+")[0];
                            if (!name.isEmpty()) {
                                new Prefs(c).setAccount(name, "cli");
                                Util.toast(c, getString(R.string.login_ok, name));
                                refresh();
                                return;
                            }
                        }
                        Dialogs.message(c, getString(R.string.login_failed), getString(
                                o.contains("@@NOGH@@") ? R.string.err_no_gh : R.string.err_cli_not_logged_in));
                    }
                    @Override public void onError(String message) {
                        setProgress("");
                        if (isAdded()) Dialogs.message(c, getString(R.string.login_failed), message);
                    }
                });
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        });
    }

    private void sync() {
        final Context c = requireContext();
        final String token = new SecureStore(c).get(SecureStore.TOKEN);
        if (token == null) {
            Util.toast(c, getString(R.string.err_no_token));
            return;
        }
        ((MainActivity) requireActivity()).withTermuxPermission(() -> {
            // Streams into a console, but the token goes via stdin and is never shown.
            Run.go(this, getString(R.string.sync_termux),
                    scriptWithStdin(c, token), null);
        });
    }

    private TermuxBridge.Request scriptWithStdin(Context c, String token) {
        try {
            return TermuxBridge.script(c, "login-token.sh", TermuxBridge.HOME).withStdin(token);
        } catch (Exception e) {
            return new TermuxBridge.Request("false");
        }
    }

    private void logout() {
        final Context c = requireContext();
        Dialogs.confirm(c, getString(R.string.logout), getString(R.string.confirm_logout), getString(R.string.logout), () -> {
            GitHubAuth.logout(c, new TermuxBridge.Listener() {
                @Override public void onOutput(String chunk) { }
                @Override public void onFinished(int exitCode, String out) { done(); }
                @Override public void onError(String message) { done(); }
                private void done() {
                    Util.toast(c, getString(R.string.logged_out));
                    if (isAdded()) refresh();
                }
            });
            refresh();
        });
    }
}
