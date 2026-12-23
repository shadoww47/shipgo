package com.reyanshraw.shipgo;

import android.content.Context;

/** Open issues and pull requests of the current repository, through the GitHub CLI. */
public class IssuesActivity extends BrowseActivity {
    private boolean prs;

    @Override int titleRes() { return R.string.explore_issues; }

    @Override
    void load() {
        setButtons(getString(R.string.i_issues), getString(R.string.i_prs), prs ? null : getString(R.string.i_new));
        btn1.setOnClickListener(v -> { prs = false; load(); });
        btn2.setOnClickListener(v -> { prs = true; load(); });
        btn3.setOnClickListener(v -> newIssue());
        String jq = prs
                ? ".[] | \"\\(.number)\\t\\(.title)\\t\\(.headRefName)\""
                : ".[] | \"\\(.number)\\t\\(.title)\\t\\(.author.login)\"";
        String fields = prs ? "number,title,headRefName" : "number,title,author";
        quiet(new TermuxBridge.Request("gh", prs ? "pr" : "issue", "list", "--limit", "50", "--json", fields, "--jq", jq).in(workdir()), (code, out) -> {
            clearList();
            if (code != 0) {
                addNote(getString(R.string.i_failed) + "\n" + out.trim());
                return;
            }
            for (String line : out.split("\n")) {
                String[] f = line.split("\t", 3);
                if (f.length < 3 || !f[0].matches("[0-9]+")) continue;
                final String num = f[0];
                addRow(prs ? R.drawable.ic_pr : R.drawable.ic_issue, "#" + num + "  " + f[1], f[2], v -> menu(num, f[1]));
            }
            if (list.getChildCount() == 0) addNote(getString(prs ? R.string.i_no_prs : R.string.i_no_issues));
        });
    }

    private void newIssue() {
        final Context c = this;
        Dialogs.input(c, getString(R.string.i_new), getString(R.string.hint_issue_title), false, false, title ->
                Dialogs.input(c, getString(R.string.i_new), getString(R.string.hint_issue_body), true, false, body ->
                        console(getString(R.string.i_new), new TermuxBridge.Request("gh", "issue", "create", "--title", title, "--body", body).in(workdir()), (code, o) -> load())));
    }

    private void menu(final String num, String title) {
        final Context c = this;
        String[] items = prs
                ? new String[] {getString(R.string.i_view), getString(R.string.i_checks), getString(R.string.i_checkout)}
                : new String[] {getString(R.string.i_view), getString(R.string.i_comment), getString(R.string.i_close)};
        Dialogs.choice(c, "#" + num + " " + title, items, i -> {
            if (i == 0) {
                console("#" + num, new TermuxBridge.Request("gh", prs ? "pr" : "issue", "view", num).in(workdir()), null);
            } else if (prs) {
                if (i == 1) console(getString(R.string.i_checks), new TermuxBridge.Request("gh", "pr", "checks", num).in(workdir()), null);
                else console(getString(R.string.i_checkout), new TermuxBridge.Request("gh", "pr", "checkout", num).in(workdir()), null);
            } else if (i == 1) {
                Dialogs.input(c, getString(R.string.i_comment), getString(R.string.hint_comment), false, false, text ->
                        console(getString(R.string.i_comment), new TermuxBridge.Request("gh", "issue", "comment", num, "--body", text).in(workdir()), null));
            } else {
                Dialogs.confirm(c, getString(R.string.i_close), getString(R.string.confirm_close_issue, num), getString(R.string.i_close), () ->
                        console(getString(R.string.i_close), new TermuxBridge.Request("gh", "issue", "close", num).in(workdir()), (code, o) -> load()));
            }
        });
    }
}
