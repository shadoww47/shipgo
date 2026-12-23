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

import org.json.JSONObject;

import java.util.List;

/** Home screen: current project, live repo status, recent commits and one-tap actions. */
public class DashboardFragment extends Fragment {
    private TextView project;
    private TextView banner;
    private View bannerCard;
    private TextView branch;
    private TextView detail;
    private TextView log;
    private TextView quickText;
    private View quickCard;
    private TermuxBridge.Handle handle;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup p, @Nullable Bundle s) {
        View v = inf.inflate(R.layout.fragment_dashboard, p, false);
        project = v.findViewById(R.id.dash_project);
        banner = v.findViewById(R.id.dash_banner_text);
        bannerCard = v.findViewById(R.id.dash_banner);
        branch = v.findViewById(R.id.dash_branch);
        detail = v.findViewById(R.id.dash_detail);
        log = v.findViewById(R.id.dash_log);

        v.findViewById(R.id.dash_switch).setOnClickListener(b -> pickProject());
        v.findViewById(R.id.dash_refresh).setOnClickListener(b -> refresh());
        v.findViewById(R.id.dash_banner_btn).setOnClickListener(b ->
                ((MainActivity) requireActivity()).selectTab(R.id.nav_settings));

        quickText = v.findViewById(R.id.dash_quick_text);
        quickCard = v.findViewById(R.id.dash_quick);
        quickCard.setOnClickListener(b -> ((MainActivity) requireActivity()).selectTab(R.id.nav_settings));
        v.findViewById(R.id.dash_push_files).setOnClickListener(b -> startActivity(new android.content.Intent(requireContext(), PushActivity.class)));
        v.findViewById(R.id.dash_commit).setOnClickListener(b -> commit());
        v.findViewById(R.id.dash_push).setOnClickListener(b -> Run.shipgo(this, getString(R.string.act_push), "--yes", "push"));
        v.findViewById(R.id.dash_sync).setOnClickListener(b -> Run.shipgo(this, getString(R.string.act_sync), "--yes", "sync"));
        v.findViewById(R.id.dash_scan).setOnClickListener(b -> Run.shipgo(this, getString(R.string.act_scan), "scan", "--all"));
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
        if (handle != null) handle.cancel();
    }

    private void commit() {
        if (!Run.hasProject(this)) return;
        Dialogs.input(requireContext(), getString(R.string.act_commit_all), getString(R.string.hint_commit_msg), true, false, msg -> {
            if (msg.isEmpty()) Run.shipgo(this, getString(R.string.act_commit_all), "--yes", "commit", "-A");
            else Run.shipgo(this, getString(R.string.act_commit_all), "--yes", "commit", "-A", "-m", msg);
        });
    }

    private void pickProject() {
        final List<String> all = new Prefs(requireContext()).projects();
        if (all.isEmpty()) {
            ((MainActivity) requireActivity()).selectTab(R.id.nav_projects);
            return;
        }
        Dialogs.choice(requireContext(), getString(R.string.switch_project), all.toArray(new String[0]), i -> {
            new Prefs(requireContext()).setCurrentProject(all.get(i));
            refresh();
        });
    }

    private void refresh() {
        if (!isAdded()) return;
        final android.content.Context c = requireContext();
        final Prefs prefs = new Prefs(c);
        String cur = prefs.currentProject();
        project.setText(cur.isEmpty() ? getString(R.string.no_project) : cur);
        updateQuickStart(c, prefs);

        if (!TermuxBridge.isTermuxInstalled(c)) {
            showBanner(getString(R.string.err_termux_missing));
            clearStatus();
            return;
        }
        if (!TermuxBridge.hasPermission(c)) {
            showBanner(getString(R.string.banner_permission));
            clearStatus();
            return;
        }
        if (cur.isEmpty()) {
            showBanner(getString(R.string.banner_no_project));
            clearStatus();
            return;
        }
        bannerCard.setVisibility(View.GONE);
        branch.setText(R.string.loading);
        try {
            if (handle != null) handle.cancel();
            handle = TermuxBridge.run(c, TermuxBridge.script(c, "dash.sh", Run.workdir(c)), new TermuxBridge.Listener() {
                @Override public void onOutput(String chunk) { }
                @Override public void onFinished(int exitCode, String out) { if (isAdded()) render(out); }
                @Override public void onError(String message) {
                    if (!isAdded()) return;
                    showBanner(message);
                    clearStatus();
                }
            });
        } catch (Exception e) {
            showBanner(String.valueOf(e.getMessage()));
        }
    }

    private void render(String out) {
        out = Util.stripAnsi(out);
        new Prefs(requireContext()).setBackendOk(!out.contains("@@NOSHIPGO@@"));
        updateQuickStart(requireContext(), new Prefs(requireContext()));
        if (out.contains("@@NOSHIPGO@@")) {
            showBanner(getString(R.string.banner_install));
            clearStatus();
            return;
        }
        if (out.contains("@@NOREPO@@")) {
            branch.setText(R.string.not_a_repo);
            detail.setText(R.string.not_a_repo_hint);
            log.setText("");
            return;
        }
        String[] parts = out.split("@@LOG@@", 2);
        String json = parts[0];
        int a = json.indexOf('{');
        int z = json.lastIndexOf('}');
        try {
            JSONObject o = new JSONObject(json.substring(a, z + 1));
            String up = o.optString("upstream", "");
            branch.setText(o.optString("branch", "?") + (o.optBoolean("protected") ? "  \uD83D\uDD12" : ""));
            StringBuilder d = new StringBuilder();
            d.append(getString(R.string.d_upstream, up.isEmpty() ? getString(R.string.none) : up)).append('\n');
            d.append(getString(R.string.d_ahead_behind, o.optInt("ahead"), o.optInt("behind"))).append('\n');
            d.append(getString(R.string.d_changes, o.optInt("staged"), o.optInt("unstaged"), o.optInt("untracked"))).append('\n');
            String tag = o.optString("last_tag", "");
            d.append(getString(R.string.d_tag, tag.isEmpty() ? getString(R.string.none) : tag));
            detail.setText(d);
            String summary = getString(R.string.widget_summary, o.optInt("ahead"), o.optInt("behind"),
                    o.optInt("staged") + o.optInt("unstaged") + o.optInt("untracked"));
            WidgetData.save(requireContext(), new Prefs(requireContext()).currentProject(), o.optString("branch", ""), summary);
        } catch (Exception e) {
            branch.setText(R.string.status_unreadable);
            detail.setText(json.trim());
        }
        log.setText(parts.length > 1 ? parts[1].trim() : "");
    }

    private void updateQuickStart(Context c, Prefs p) {
        boolean termux = TermuxBridge.isTermuxInstalled(c) && TermuxBridge.hasPermission(c);
        boolean backend = p.backendOk();
        boolean login = !p.loginName().isEmpty();
        boolean proj = !p.currentProject().isEmpty();
        if (termux && backend && login && proj) {
            quickCard.setVisibility(View.GONE);
            return;
        }
        quickText.setText(getString(R.string.quick_steps,
                mark(termux), mark(backend), mark(login), mark(proj)));
        quickCard.setVisibility(View.VISIBLE);
    }

    private static String mark(boolean done) { return done ? "\u2705" : "\u2B1C"; }

    private void showBanner(String text) {
        banner.setText(text);
        bannerCard.setVisibility(View.VISIBLE);
    }

    private void clearStatus() {
        branch.setText("—");
        detail.setText("");
        log.setText("");
    }
}
