package com.reyanshraw.shipgo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/** Every ShipGo command grouped by purpose. Inputs go in as separate arguments, never into a shell. */
public class ActionsFragment extends Fragment {

    private static final int NONE = 0;
    private static final int TEXT = 1;
    private static final int TEXT_OPTIONAL = 2;
    private static final int CHOICE = 3;

    private static final class Action {
        final int title;
        final int subtitle;
        final String[] base;
        int kind = NONE;
        int hint;
        String flag;                 // put before the typed text, e.g. "-m"
        String[] choiceLabels;       // shown in the picker
        String[] choiceValues;       // appended to the command
        int confirm;                 // string id of a confirmation message (0 = none)

        Action(int title, int subtitle, String... base) {
            this.title = title;
            this.subtitle = subtitle;
            this.base = base;
        }
        Action text(int hint, String flag, boolean optional) { this.kind = optional ? TEXT_OPTIONAL : TEXT; this.hint = hint; this.flag = flag; return this; }
        Action choice(String[] labels, String[] values) { this.kind = CHOICE; this.choiceLabels = labels; this.choiceValues = values; return this; }
        Action confirm(int msg) { this.confirm = msg; return this; }
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup p, @Nullable Bundle s) {
        View v = inf.inflate(R.layout.fragment_list, p, false);
        LinearLayout list = v.findViewById(R.id.list);

        header(inf, list, R.string.grp_explore);
        exploreRow(inf, list, R.string.explore_history, R.string.explore_history_s, HistoryActivity.class);
        exploreRow(inf, list, R.string.explore_branches, R.string.explore_branches_s, BranchesActivity.class);
        exploreRow(inf, list, R.string.explore_issues, R.string.explore_issues_s, IssuesActivity.class);
        exploreRow(inf, list, R.string.explore_files, R.string.explore_files_s, FilesActivity.class);

        header(inf, list, R.string.grp_daily);
        row(inf, list, new Action(R.string.act_status, R.string.act_status_s, "status"));
        row(inf, list, new Action(R.string.act_commit_all, R.string.act_commit_all_s, "--yes", "commit", "-A").text(R.string.hint_commit_msg, "-m", true));
        row(inf, list, new Action(R.string.act_push, R.string.act_push_s, "--yes", "push"));
        row(inf, list, new Action(R.string.act_sync, R.string.act_sync_s, "--yes", "sync"));
        row(inf, list, new Action(R.string.act_start, R.string.act_start_s, "--yes", "start").text(R.string.hint_branch, null, false));
        row(inf, list, new Action(R.string.act_pull, R.string.act_pull_s, "--yes", "pull"));
        row(inf, list, new Action(R.string.act_log, R.string.act_log_s, "log", "20"));

        header(inf, list, R.string.grp_safety);
        row(inf, list, new Action(R.string.act_scan, R.string.act_scan_s, "scan", "--all"));
        row(inf, list, new Action(R.string.act_undo, R.string.act_undo_s, "--yes", "undo").confirm(R.string.confirm_undo));
        row(inf, list, new Action(R.string.act_recover, R.string.act_recover_s, "recover"));
        row(inf, list, new Action(R.string.act_recover_n, R.string.act_recover_n_s, "--yes", "recover").text(R.string.hint_number, null, false));
        row(inf, list, new Action(R.string.act_backups, R.string.act_backups_s, "backups"));
        row(inf, list, new Action(R.string.act_restore, R.string.act_restore_s, "--yes", "restore").text(R.string.hint_number, null, false).confirm(R.string.confirm_restore));
        row(inf, list, new Action(R.string.act_force, R.string.act_force_s, "--yes", "force").confirm(R.string.confirm_force));
        row(inf, list, new Action(R.string.act_hooks, R.string.act_hooks_s, "hooks", "install"));

        header(inf, list, R.string.grp_pr);
        row(inf, list, new Action(R.string.act_pr, R.string.act_pr_s, "--yes", "pr").text(R.string.hint_pr_title, null, true));
        row(inf, list, new Action(R.string.act_pr_draft, R.string.act_pr_draft_s, "--yes", "draft-pr").text(R.string.hint_pr_title, null, true));
        row(inf, list, new Action(R.string.act_mr, R.string.act_mr_s, "--yes", "mr").text(R.string.hint_pr_title, null, true));
        row(inf, list, new Action(R.string.act_checks, R.string.act_checks_s, "checks"));
        row(inf, list, new Action(R.string.act_merge, R.string.act_merge_s, "--yes", "merge")
                .choice(new String[] {"Squash", "Merge commit", "Rebase"}, new String[] {"--squash", "--merge", "--rebase"})
                .confirm(R.string.confirm_merge));
        row(inf, list, new Action(R.string.act_rebase, R.string.act_rebase_s, "--yes", "rebase"));
        row(inf, list, new Action(R.string.act_conflicts, R.string.act_conflicts_s, "conflicts"));
        row(inf, list, new Action(R.string.act_stale, R.string.act_stale_s, "stale"));

        header(inf, list, R.string.grp_release);
        row(inf, list, new Action(R.string.act_next_version, R.string.act_next_version_s, "next-version"));
        row(inf, list, new Action(R.string.act_changelog, R.string.act_changelog_s, "changelog"));
        row(inf, list, new Action(R.string.act_release, R.string.act_release_s, "--yes", "release")
                .choice(new String[] {"Auto (from commits)", "Patch", "Minor", "Major"}, new String[] {"auto", "patch", "minor", "major"})
                .confirm(R.string.confirm_release));

        header(inf, list, R.string.grp_diag);
        row(inf, list, new Action(R.string.act_doctor, R.string.act_doctor_s, "doctor"));
        row(inf, list, new Action(R.string.act_whoami, R.string.act_whoami_s, "whoami"));
        row(inf, list, new Action(R.string.act_version, R.string.act_version_s, "version"));
        return v;
    }

    private void exploreRow(LayoutInflater inf, LinearLayout list, int title, int sub, final Class<?> target) {
        View r = inf.inflate(R.layout.item_row, list, false);
        ((TextView) r.findViewById(R.id.row_title)).setText(title);
        ((TextView) r.findViewById(R.id.row_sub)).setText(sub);
        setIcon(r, title == R.string.explore_history ? R.drawable.ic_history
                : title == R.string.explore_branches ? R.drawable.ic_branch
                : title == R.string.explore_issues ? R.drawable.ic_issue : R.drawable.ic_edit);
        r.setOnClickListener(x -> {
            if (Run.hasProject(this)) startActivity(new android.content.Intent(requireContext(), target));
        });
        list.addView(r);
    }

    private static void setIcon(View row, int res) {
        android.widget.ImageView iv = row.findViewById(R.id.row_icon);
        iv.setImageResource(res);
        iv.setVisibility(View.VISIBLE);
    }

    private static int iconFor(String[] base) {
        String c = "";
        for (String s : base) if (!s.startsWith("-") && !s.matches("[0-9]+")) { c = s; break; }
        switch (c) {
            case "status": return R.drawable.ic_status;
            case "commit": return R.drawable.ic_commit;
            case "push": return R.drawable.ic_push;
            case "sync": return R.drawable.ic_sync;
            case "start": return R.drawable.ic_branch;
            case "pull": return R.drawable.ic_pull;
            case "log": return R.drawable.ic_log;
            case "scan": return R.drawable.ic_scan;
            case "undo": return R.drawable.ic_undo;
            case "recover": return R.drawable.ic_recover;
            case "backups": case "restore": return R.drawable.ic_backup;
            case "force": return R.drawable.ic_force;
            case "hooks": return R.drawable.ic_hook;
            case "pr": case "draft-pr": case "mr": return R.drawable.ic_pr;
            case "checks": return R.drawable.ic_checks;
            case "merge": case "conflicts": return R.drawable.ic_merge;
            case "rebase": return R.drawable.ic_rebase;
            case "stale": return R.drawable.ic_stale;
            case "next-version": return R.drawable.ic_tag;
            case "changelog": return R.drawable.ic_changelog;
            case "release": return R.drawable.ic_release;
            case "doctor": return R.drawable.ic_doctor;
            case "whoami": return R.drawable.ic_user;
            default: return R.drawable.ic_version;
        }
    }

    private void header(LayoutInflater inf, LinearLayout list, int title) {
        TextView t = (TextView) inf.inflate(R.layout.item_header, list, false);
        t.setText(title);
        list.addView(t);
    }

    private void row(LayoutInflater inf, LinearLayout list, final Action a) {
        View r = inf.inflate(R.layout.item_row, list, false);
        ((TextView) r.findViewById(R.id.row_title)).setText(a.title);
        ((TextView) r.findViewById(R.id.row_sub)).setText(a.subtitle);
        setIcon(r, iconFor(a.base));
        r.setOnClickListener(x -> start(a));
        list.addView(r);
    }

    private void start(final Action a) {
        if (!Run.hasProject(this)) return;
        final String title = getString(a.title);
        switch (a.kind) {
            case TEXT:
            case TEXT_OPTIONAL:
                Dialogs.input(requireContext(), title, getString(a.hint), a.kind == TEXT_OPTIONAL, false,
                        value -> confirmThenRun(a, title, value));
                break;
            case CHOICE:
                Dialogs.choice(requireContext(), title, a.choiceLabels, i -> confirmThenRun(a, title, a.choiceValues[i]));
                break;
            default:
                confirmThenRun(a, title, null);
        }
    }

    private void confirmThenRun(final Action a, final String title, final String value) {
        final Runnable go = () -> {
            List<String> args = new ArrayList<>();
            for (String s : a.base) args.add(s);
            if (value != null && !value.isEmpty()) {
                if (a.flag != null) args.add(a.flag);
                args.add(value);
            }
            Run.shipgo(this, title, args.toArray(new String[0]));
        };
        if (a.confirm != 0) {
            Dialogs.confirm(requireContext(), title, getString(a.confirm), getString(R.string.continue_label), go);
        } else {
            go.run();
        }
    }
}
