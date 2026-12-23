package com.reyanshraw.shipgo;

import android.content.Context;

/** List, switch, create, merge and delete branches. */
public class BranchesActivity extends BrowseActivity {
    @Override int titleRes() { return R.string.explore_branches; }

    @Override
    void load() {
        setButtons(getString(R.string.b_new), getString(R.string.b_fetch), null);
        btn1.setOnClickListener(v -> newBranch());
        btn2.setOnClickListener(v -> console(getString(R.string.b_fetch),
                new TermuxBridge.Request("git", "fetch", "--all", "--prune").in(workdir()), (code, o) -> load()));
        quiet(new TermuxBridge.Request("git", "for-each-ref",
                "--format=%(HEAD)%1f%(refname:short)%1f%(upstream:short)%1f%(committerdate:relative)", "refs/heads").in(workdir()), (code, out) -> {
            clearList();
            if (code != 0) { addNote(out.trim()); return; }
            for (String line : out.split("\n")) {
                String[] f = line.split(US, 4);
                if (f.length < 4) continue;
                final boolean current = f[0].trim().equals("*");
                final String name = f[1];
                String sub = (f[2].isEmpty() ? getString(R.string.b_no_upstream) : f[2]) + " · " + f[3];
                addRow(current ? R.drawable.ic_check : R.drawable.ic_branch, name, sub, v -> menu(name, current));
            }
            if (list.getChildCount() == 0) addNote(getString(R.string.no_commits));
        });
    }

    private void newBranch() {
        final Context c = this;
        Dialogs.input(c, getString(R.string.b_new), getString(R.string.hint_branch_name), false, false, n -> {
            if (!Util.isSafeBranch(n)) { Util.toast(c, getString(R.string.err_bad_branch)); return; }
            console(getString(R.string.b_new), new TermuxBridge.Request("git", "switch", "-c", n).in(workdir()), (code, o) -> load());
        });
    }

    private void menu(final String name, final boolean current) {
        final Context c = this;
        if (current) {
            Util.toast(c, getString(R.string.b_is_current));
            return;
        }
        String[] items = {getString(R.string.b_switch), getString(R.string.b_merge), getString(R.string.b_delete)};
        Dialogs.choice(c, name, items, i -> {
            if (i == 0) {
                console(getString(R.string.b_switch), new TermuxBridge.Request("git", "switch", name).in(workdir()), (code, o) -> load());
            } else if (i == 1) {
                Dialogs.confirm(c, getString(R.string.b_merge), getString(R.string.confirm_merge_branch, name), getString(R.string.b_merge), () ->
                        console(getString(R.string.b_merge), new TermuxBridge.Request("git", "merge", "--no-edit", name).in(workdir()), (code, o) -> load()));
            } else {
                Dialogs.confirm(c, getString(R.string.b_delete), getString(R.string.confirm_delete_branch, name), getString(R.string.delete), () ->
                        console(getString(R.string.b_delete), new TermuxBridge.Request("git", "branch", "-d", name).in(workdir()), (code, o) -> load()));
            }
        });
    }
}
