package com.reyanshraw.shipgo;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Account tab extras: GitLab / Bitbucket credentials and the SSH key. */
final class AccountExtras {
    private AccountExtras() {}

    static void build(final Fragment f, final LinearLayout list) {
        final Context c = f.requireContext();
        final Prefs prefs = new Prefs(c);
        final LayoutInflater inf = LayoutInflater.from(c);
        list.removeAllViews();

        header(inf, list, R.string.hosts_header);
        hostRow(f, inf, list, "gitlab", R.string.host_gitlab, prefs);
        hostRow(f, inf, list, "bitbucket", R.string.host_bitbucket, prefs);

        header(inf, list, R.string.ssh_header);
        row(inf, list, c.getString(R.string.ssh_create), c.getString(R.string.ssh_create_s), v -> createKey(f));
        row(inf, list, c.getString(R.string.ssh_test), c.getString(R.string.ssh_test_s), v -> testKey(f));
        row(inf, list, c.getString(R.string.ssh_delete), c.getString(R.string.ssh_delete_s), v ->
                Dialogs.confirm(c, c.getString(R.string.ssh_delete), c.getString(R.string.confirm_ssh_delete), c.getString(R.string.delete), () -> {
                    try {
                        Run.go(f, c.getString(R.string.ssh_delete), TermuxBridge.script(c, "ssh-remove.sh", TermuxBridge.HOME), null);
                    } catch (Exception e) {
                        Util.toast(c, String.valueOf(e.getMessage()));
                    }
                }));
    }

    // ----------------------------------------------------------------- hosts ---

    private static void hostRow(final Fragment f, LayoutInflater inf, LinearLayout list, final String host, int titleRes, final Prefs prefs) {
        final Context c = f.requireContext();
        String user = prefs.hostUser(host);
        String sub = user.isEmpty() ? c.getString(R.string.host_not_connected) : c.getString(R.string.host_connected_as, user);
        row(inf, list, c.getString(titleRes), sub, v -> {
            if (prefs.hostUser(host).isEmpty()) addHost(f, host, prefs);
            else {
                String[] items = {c.getString(R.string.host_replace), c.getString(R.string.host_remove)};
                Dialogs.choice(c, c.getString(titleRes), items, i -> {
                    if (i == 0) addHost(f, host, prefs);
                    else removeHost(f, host, prefs);
                });
            }
        });
    }

    private static void addHost(final Fragment f, final String host, final Prefs prefs) {
        final Context c = f.requireContext();
        if (host.equals("gitlab")) {
            // GitLab personal/project access tokens use the fixed user name "oauth2" over HTTPS.
            askToken(f, host, "oauth2", prefs);
        } else {
            Dialogs.input(c, c.getString(R.string.host_bitbucket), c.getString(R.string.hint_username), false, false,
                    user -> askToken(f, host, user, prefs));
        }
    }

    private static void askToken(final Fragment f, final String host, final String user, final Prefs prefs) {
        final Context c = f.requireContext();
        if (!user.matches("[A-Za-z0-9._-]+")) {
            Util.toast(c, c.getString(R.string.err_bad_username));
            return;
        }
        Dialogs.input(c, c.getString(host.equals("gitlab") ? R.string.host_gitlab : R.string.host_bitbucket),
                c.getString(host.equals("gitlab") ? R.string.hint_gitlab_token : R.string.hint_bb_token), false, true, token -> {
                    try {
                        TermuxBridge.Request r = TermuxBridge.script(c, "login-host.sh", TermuxBridge.HOME, host, user).withStdin(token);
                        Run.go(f, c.getString(R.string.hosts_header), r, (code, out) -> {
                            if (code == 0) {
                                prefs.setHostUser(host, user);
                                View v = f.getView();
                                if (v != null) build(f, (LinearLayout) v.findViewById(R.id.acc_more));
                            }
                        });
                    } catch (Exception e) {
                        Util.toast(c, String.valueOf(e.getMessage()));
                    }
                });
    }

    private static void removeHost(final Fragment f, final String host, final Prefs prefs) {
        final Context c = f.requireContext();
        try {
            Run.go(f, c.getString(R.string.host_remove), TermuxBridge.script(c, "logout-host.sh", TermuxBridge.HOME, host), (code, out) -> {
                prefs.setHostUser(host, "");
                View v = f.getView();
                if (v != null) build(f, (LinearLayout) v.findViewById(R.id.acc_more));
            });
        } catch (Exception e) {
            Util.toast(c, String.valueOf(e.getMessage()));
        }
    }

    // ------------------------------------------------------------------- ssh ---

    private static void createKey(final Fragment f) {
        final Context c = f.requireContext();
        try {
            Run.go(f, c.getString(R.string.ssh_create), TermuxBridge.script(c, "ssh-setup.sh", TermuxBridge.HOME), (code, out) -> {
                if (code != 0) return;
                int i = out.indexOf("@@PUBKEY@@");
                if (i < 0) return;
                final String key = out.substring(i + 10).trim().split("\n")[0].trim();
                Util.copy(c, "SSH public key", key);
                new MaterialAlertDialogBuilder(f.requireContext())
                        .setTitle(R.string.ssh_key_ready)
                        .setMessage(c.getString(R.string.ssh_key_ready_msg, key))
                        .setPositiveButton(R.string.copy, (d, w) -> Util.copy(c, "SSH public key", key))
                        .setNeutralButton(R.string.ssh_add_github, (d, w) -> {
                            try {
                                Run.go(f, c.getString(R.string.ssh_add_github), TermuxBridge.script(c, "ssh-add-github.sh", TermuxBridge.HOME), null);
                            } catch (Exception e) {
                                Util.toast(c, String.valueOf(e.getMessage()));
                            }
                        })
                        .setNegativeButton(R.string.ssh_open_settings, (d, w) -> Util.openUrl(c, "https://github.com/settings/ssh/new"))
                        .show();
            });
        } catch (Exception e) {
            Util.toast(c, String.valueOf(e.getMessage()));
        }
    }

    private static void testKey(final Fragment f) {
        final Context c = f.requireContext();
        final String[] hosts = {"github", "gitlab", "bitbucket"};
        Dialogs.choice(c, c.getString(R.string.ssh_test), new String[] {"GitHub", "GitLab", "Bitbucket"}, i -> {
            try {
                Run.go(f, c.getString(R.string.ssh_test), TermuxBridge.script(c, "ssh-test.sh", TermuxBridge.HOME, hosts[i]), null);
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        });
    }

    // --------------------------------------------------------------- helpers ---

    private static void header(LayoutInflater inf, LinearLayout list, int title) {
        TextView t = (TextView) inf.inflate(R.layout.item_header, list, false);
        t.setText(title);
        list.addView(t);
    }

    private static void row(LayoutInflater inf, LinearLayout list, String title, String sub, View.OnClickListener l) {
        View r = inf.inflate(R.layout.item_row, list, false);
        android.widget.ImageView iv = r.findViewById(R.id.row_icon);
        iv.setImageResource(R.drawable.ic_key);
        iv.setVisibility(View.VISIBLE);
        ((TextView) r.findViewById(R.id.row_title)).setText(title);
        ((TextView) r.findViewById(R.id.row_sub)).setText(sub);
        r.setOnClickListener(l);
        list.addView(r);
    }
}
