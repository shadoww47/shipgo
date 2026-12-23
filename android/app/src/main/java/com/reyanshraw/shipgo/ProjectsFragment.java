package com.reyanshraw.shipgo;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Projects live in Termux at ~/projects/NAME. Import/export ZIPs, clone, publish. */
public class ProjectsFragment extends Fragment {
    private LinearLayout list;
    private Uri pendingZip;

    private final ActivityResultLauncher<String[]> picker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) onZipPicked(uri);
            });

    private final ActivityResultLauncher<String> legacyStorage =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && pendingZip != null) onZipPicked(pendingZip);
                else Util.toast(requireContext(), getString(R.string.err_storage_permission));
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup p, @Nullable Bundle s) {
        View v = inf.inflate(R.layout.fragment_projects, p, false);
        list = v.findViewById(R.id.proj_list);
        v.findViewById(R.id.proj_import).setOnClickListener(b ->
                picker.launch(new String[] {"application/zip", "application/x-zip-compressed", "application/octet-stream"}));
        v.findViewById(R.id.proj_push).setOnClickListener(b -> startActivity(new Intent(requireContext(), PushActivity.class)));
        v.findViewById(R.id.proj_clone).setOnClickListener(b -> cloneRepo());
        v.findViewById(R.id.proj_scan).setOnClickListener(b -> scanTermux());
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        renderList();
    }

    private void renderList() {
        if (list == null) return;
        list.removeAllViews();
        final Prefs prefs = new Prefs(requireContext());
        List<String> names = prefs.projects();
        if (names.isEmpty()) {
            TextView t = new TextView(requireContext());
            t.setText(R.string.proj_empty);
            t.setPadding(0, 24, 0, 24);
            list.addView(t);
            return;
        }
        LayoutInflater inf = LayoutInflater.from(requireContext());
        for (final String n : names) {
            View r = inf.inflate(R.layout.item_row, list, false);
            android.widget.ImageView iv = r.findViewById(R.id.row_icon);
            iv.setImageResource(R.drawable.ic_folder_o);
            iv.setVisibility(View.VISIBLE);
            ((TextView) r.findViewById(R.id.row_title)).setText(n.equals(prefs.currentProject()) ? n + "  \u2713" : n);
            ((TextView) r.findViewById(R.id.row_sub)).setText("~/projects/" + n);
            r.setOnClickListener(x -> projectMenu(n));
            list.addView(r);
        }
    }

    private void projectMenu(final String name) {
        String[] items = {getString(R.string.pm_select), getString(R.string.pm_export), getString(R.string.pm_publish),
                getString(R.string.pm_forget), getString(R.string.pm_delete)};
        Dialogs.choice(requireContext(), name, items, i -> {
            switch (i) {
                case 0:
                    new Prefs(requireContext()).setCurrentProject(name);
                    renderList();
                    break;
                case 1: export(name); break;
                case 2: publish(name); break;
                case 3:
                    new Prefs(requireContext()).removeProject(name);
                    renderList();
                    break;
                default: deleteFolder(name);
            }
        });
    }

    // ------------------------------------------------------------------ import ---

    private void onZipPicked(final Uri uri) {
        final Context c = requireContext();
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(c, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendingZip = uri;
            legacyStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        pendingZip = null;
        final String suggested = Util.sanitizeName(ZipExchange.displayName(c, uri));
        Dialogs.input(c, getString(R.string.import_title), getString(R.string.hint_project_name) + " (" + suggested + ")", true, false, typed -> {
            final String name = Util.sanitizeName(typed.isEmpty() ? suggested : typed);
            String[] opts = {getString(R.string.imp_only), getString(R.string.imp_private), getString(R.string.imp_public), getString(R.string.imp_remote)};
            Dialogs.choice(c, getString(R.string.import_what), opts, which -> {
                if (which == 3) {
                    Dialogs.input(c, getString(R.string.imp_remote), "https://github.com/you/repo.git", false, false, url -> {
                        if (!Util.isSafeRemoteUrl(url)) { Util.toast(c, getString(R.string.err_bad_url)); return; }
                        doImport(uri, name, url, null);
                    });
                } else if (which == 1) doImport(uri, name, "", "private");
                else if (which == 2) {
                    Dialogs.confirm(c, getString(R.string.imp_public), getString(R.string.confirm_public), getString(R.string.continue_label),
                            () -> doImport(uri, name, "", "public"));
                } else doImport(uri, name, "", null);
            });
        });
    }

    private void doImport(final Uri uri, final String name, final String remote, @Nullable final String visibility) {
        final Context c = requireContext().getApplicationContext();
        Util.toast(c, getString(R.string.copying_zip));
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                final String file = ZipExchange.copyToDownloads(c, uri, name + ".zip");
                main.post(() -> {
                    if (!isAdded()) return;
                    try {
                        String zipPath = ZipExchange.termuxDir() + "/" + file;
                        String dir = TermuxBridge.projectDir(name);
                        TermuxBridge.Request r;
                        if (visibility == null) {
                            r = TermuxBridge.script(c, "import.sh", TermuxBridge.HOME, zipPath, dir, remote);
                        } else {
                            String body = Util.readAssetText(c, "termux/import.sh") + "\nset -- \"$4\" \"$5\"\n"
                                    + Util.readAssetText(c, "termux/create-repo.sh");
                            r = new TermuxBridge.Request("bash", "-c", body, "import-publish", zipPath, dir, "", name, visibility)
                                    .in(TermuxBridge.HOME);
                        }
                        Run.go(this, getString(R.string.import_title), r, (code, out) -> {
                            if (code == 0) {
                                new Prefs(c).addProject(name);
                                if (isAdded()) renderList();
                            }
                        });
                    } catch (Exception e) {
                        Util.toast(c, String.valueOf(e.getMessage()));
                    }
                });
            } catch (Exception e) {
                main.post(() -> Util.toast(c, getString(R.string.err_copy_zip) + " " + e.getMessage()));
            }
        }, "shipgo-copy-zip").start();
    }

    // ------------------------------------------------------------------ export ---

    private void export(final String name) {
        final Context c = requireContext();
        String[] opts = {getString(R.string.exp_no_git), getString(R.string.exp_with_git)};
        Dialogs.choice(c, getString(R.string.pm_export), opts, which -> {
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
            final String out = ZipExchange.termuxDir() + "/" + name + "-" + stamp + ".zip";
            try {
                TermuxBridge.Request r = TermuxBridge.script(c, "export.sh", TermuxBridge.HOME,
                        TermuxBridge.projectDir(name), out, which == 1 ? "git" : "");
                Run.go(this, getString(R.string.pm_export), r, (code, text) -> {
                    if (code == 0 && isAdded()) {
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle(R.string.export_done)
                                .setMessage(getString(R.string.export_done_msg, name + "-" + stamp + ".zip"))
                                .setNegativeButton(R.string.close, null)
                                .setPositiveButton(R.string.open_downloads, (d, w) -> {
                                    try {
                                        startActivity(new Intent("android.intent.action.VIEW_DOWNLOADS"));
                                    } catch (Exception e) {
                                        Util.toast(requireContext(), "Downloads/ShipGo");
                                    }
                                })
                                .show();
                    }
                });
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        });
    }

    // ------------------------------------------------------------ publish/clone ---

    private void publish(final String name) {
        final Context c = requireContext();
        String[] opts = {getString(R.string.imp_private), getString(R.string.imp_public)};
        Dialogs.choice(c, getString(R.string.pm_publish), opts, which -> {
            final String vis = which == 0 ? "private" : "public";
            final Runnable go = () -> {
                try {
                    TermuxBridge.Request r = TermuxBridge.script(c, "create-repo.sh", TermuxBridge.projectDir(name), name, vis);
                    Run.go(this, getString(R.string.pm_publish), r, null);
                } catch (Exception e) {
                    Util.toast(c, String.valueOf(e.getMessage()));
                }
            };
            if (which == 1) Dialogs.confirm(c, getString(R.string.imp_public), getString(R.string.confirm_public), getString(R.string.continue_label), go);
            else go.run();
        });
    }

    private void cloneRepo() {
        final Context c = requireContext();
        Dialogs.input(c, getString(R.string.clone), "https://github.com/owner/repo.git", false, false, url -> {
            if (!Util.isSafeRemoteUrl(url)) { Util.toast(c, getString(R.string.err_bad_url)); return; }
            String last = url.substring(Math.max(url.lastIndexOf('/'), url.lastIndexOf(':')) + 1);
            if (last.endsWith(".git")) last = last.substring(0, last.length() - 4);
            final String name = Util.sanitizeName(last);
            TermuxBridge.Request r = new TermuxBridge.Request("git", "clone", "--", url, TermuxBridge.projectDir(name))
                    .in(TermuxBridge.HOME + "/projects");
            Run.go(this, getString(R.string.clone), r, (code, out) -> {
                if (code == 0) {
                    new Prefs(c).addProject(name);
                    if (isAdded()) renderList();
                }
            });
        });
    }

    private void scanTermux() {
        final Context c = requireContext();
        ((MainActivity) requireActivity()).withTermuxPermission(() -> {
            try {
                TermuxBridge.run(c, TermuxBridge.script(c, "list-projects.sh", TermuxBridge.HOME), new TermuxBridge.Listener() {
                    @Override public void onOutput(String chunk) { }
                    @Override public void onFinished(int exitCode, String out) {
                        List<String> found = new ArrayList<>();
                        for (String line : Util.stripAnsi(out).split("\n")) {
                            String n = line.trim();
                            if (!n.isEmpty() && n.equals(Util.sanitizeName(n))) found.add(n);
                        }
                        Prefs p = new Prefs(c);
                        p.setProjects(found);
                        if (!found.contains(p.currentProject())) p.setCurrentProject(found.isEmpty() ? "" : found.get(0));
                        if (isAdded()) renderList();
                        Util.toast(c, getString(R.string.found_projects, found.size()));
                    }
                    @Override public void onError(String message) { Util.toast(c, message); }
                });
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        });
    }

    private void deleteFolder(final String name) {
        final Context c = requireContext();
        Dialogs.confirm(c, getString(R.string.pm_delete), getString(R.string.confirm_delete_folder, name), getString(R.string.delete), () -> {
            try {
                TermuxBridge.Request r = TermuxBridge.script(c, "delete-project.sh", TermuxBridge.HOME, name);
                Run.go(this, getString(R.string.pm_delete), r, (code, out) -> {
                    if (code == 0) {
                        new Prefs(c).removeProject(name);
                        if (isAdded()) renderList();
                    }
                });
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        });
    }
}
