package com.reyanshraw.shipgo;

import android.content.Context;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Commit history of the current project: view a commit, copy its hash, branch from it, or revert it. */
public class HistoryActivity extends BrowseActivity {
    @Override int titleRes() { return R.string.explore_history; }

    @Override
    void load() {
        setButtons(null, null, null);
        quiet(new TermuxBridge.Request("git", "log", "-n", "100", "--pretty=format:%h%x1f%an%x1f%ar%x1f%s").in(workdir()), (code, out) -> {
            clearList();
            if (code != 0) {
                addNote(out.contains("does not have any commits") ? getString(R.string.no_commits) : out.trim());
                return;
            }
            for (String line : out.split("\n")) {
                String[] f = line.split(US, 4);
                if (f.length < 4) continue;
                final String hash = f[0];
                addRow(R.drawable.ic_commit, f[3], hash + " · " + f[1] + " · " + f[2], v -> menu(hash, f[3]));
            }
            if (list.getChildCount() == 0) addNote(getString(R.string.no_commits));
        });
    }

    private void menu(final String hash, final String subject) {
        final Context c = this;
        String[] items = {getString(R.string.h_view), getString(R.string.h_copy), getString(R.string.h_branch), getString(R.string.h_revert)};
        Dialogs.choice(c, subject, items, i -> {
            switch (i) {
                case 0:
                    console(hash, new TermuxBridge.Request("git", "show", "--stat", "--patch", "--no-color", "-n", "1", hash).in(workdir()), null);
                    break;
                case 1:
                    Util.copy(c, "commit", hash);
                    Util.toast(c, getString(R.string.copied));
                    break;
                case 2:
                    Dialogs.input(c, getString(R.string.h_branch), getString(R.string.hint_branch_name), false, false, n -> {
                        if (!Util.isSafeBranch(n)) { Util.toast(c, getString(R.string.err_bad_branch)); return; }
                        console(getString(R.string.h_branch), new TermuxBridge.Request("git", "switch", "-c", n, hash).in(workdir()), null);
                    });
                    break;
                default:
                    Dialogs.confirm(c, getString(R.string.h_revert), getString(R.string.confirm_revert, hash), getString(R.string.h_revert), () ->
                            console(getString(R.string.h_revert), new TermuxBridge.Request("git", "revert", "--no-edit", hash).in(workdir()), (code, o) -> load()));
            }
        });
    }
}
