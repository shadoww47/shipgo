package com.reyanshraw.shipgo;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.CheckBox;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.documentfile.provider.DocumentFile;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Wizard: pick files, a folder or a ZIP, choose a host and repository (new or existing, public or private),
 * set branch, commit message and starter files, then push. Everything is packed into one ZIP, copied to
 * Downloads/ShipGo, and handled in Termux by push-files.sh (secret scan first).
 */
public class PushActivity extends AppCompatActivity implements TermuxPermissionHost {
    private final List<Uri> files = new ArrayList<>();
    private Uri tree;
    private Uri zip;
    private String sourceName = "";

    private TextView source;
    private TextInputEditText name;
    private TextInputEditText target;
    private TextInputLayout targetLayout;
    private TextInputEditText branch;
    private TextInputEditText msg;
    private RadioGroup rgHost;
    private RadioGroup rgMode;
    private RadioGroup rgVis;
    private MaterialButton chooseRepo;
    private MaterialButton start;
    private TextView progress;

    private Runnable afterPermission;
    private ActivityResultLauncher<String> termuxPermission;
    private ActivityResultLauncher<String> legacyStorage;
    private ActivityResultLauncher<String[]> pickFiles;
    private ActivityResultLauncher<Uri> pickFolder;
    private ActivityResultLauncher<String[]> pickZip;

    @Override
    protected void onCreate(Bundle b) {
        Style.apply(this);
        EdgeToEdge.enable(this);
        super.onCreate(b);
        AppLock.applySecureFlag(this);
        setContentView(R.layout.activity_push);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.push_root), (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        Toolbar tb = findViewById(R.id.push_toolbar);
        setSupportActionBar(tb);
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setTitle(R.string.push_title);

        source = findViewById(R.id.push_source);
        name = findViewById(R.id.push_name);
        target = findViewById(R.id.push_target);
        targetLayout = findViewById(R.id.push_target_layout);
        branch = findViewById(R.id.push_branch);
        msg = findViewById(R.id.push_msg);
        rgHost = findViewById(R.id.rg_host);
        rgMode = findViewById(R.id.rg_mode);
        rgVis = findViewById(R.id.rg_vis);
        chooseRepo = findViewById(R.id.push_choose_repo);
        start = findViewById(R.id.push_start);
        progress = findViewById(R.id.push_progress);

        termuxPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Runnable r = afterPermission;
            afterPermission = null;
            if (granted && r != null) r.run();
            else if (!granted) Dialogs.message(this, getString(R.string.termux_perm_title), getString(R.string.err_termux_permission));
        });
        legacyStorage = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) startPush();
            else Util.toast(this, getString(R.string.err_storage_permission));
        });
        pickFiles = registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
            if (uris == null || uris.isEmpty()) return;
            clearSource();
            files.addAll(uris);
            sourceName = getString(R.string.push_files_count, uris.size());
            suggestName(Util.sanitizeName(ZipExchange.displayName(this, uris.get(0))).replaceAll("\\.[A-Za-z0-9]+$", ""));
            showSource();
        });
        pickFolder = registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
            if (uri == null) return;
            clearSource();
            tree = uri;
            DocumentFile d = DocumentFile.fromTreeUri(this, uri);
            String n = d == null || d.getName() == null ? "folder" : d.getName();
            sourceName = getString(R.string.push_folder_named, n);
            suggestName(Util.sanitizeName(n));
            showSource();
        });
        pickZip = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) return;
            clearSource();
            zip = uri;
            String n = ZipExchange.displayName(this, uri);
            sourceName = getString(R.string.push_zip_named, n);
            suggestName(Util.sanitizeName(n));
            showSource();
        });

        findViewById(R.id.push_pick_files).setOnClickListener(v -> pickFiles.launch(new String[] {"*/*"}));
        findViewById(R.id.push_pick_folder).setOnClickListener(v -> pickFolder.launch(null));
        findViewById(R.id.push_pick_zip).setOnClickListener(v ->
                pickZip.launch(new String[] {"application/zip", "application/x-zip-compressed", "application/octet-stream"}));
        RadioGroup.OnCheckedChangeListener ui = (g, id) -> updateUi();
        rgHost.setOnCheckedChangeListener(ui);
        rgMode.setOnCheckedChangeListener(ui);
        chooseRepo.setOnClickListener(v -> chooseFromGithub());
        start.setOnClickListener(v -> validateAndStart());
        updateUi();
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppLock.check(this, findViewById(R.id.lock_overlay), findViewById(R.id.lock_button));
    }

    @Override
    protected void onStop() {
        super.onStop();
        AppLock.markLeft();
    }

    @Override
    public void withTermuxPermission(Runnable r) {
        if (TermuxBridge.hasPermission(this)) {
            r.run();
        } else {
            afterPermission = r;
            termuxPermission.launch(TermuxBridge.PERMISSION);
        }
    }

    // ------------------------------------------------------------------ ui ---

    private void clearSource() {
        files.clear();
        tree = null;
        zip = null;
    }

    private void showSource() {
        source.setText(sourceName);
    }

    private void suggestName(String n) {
        if (name.getText() == null || name.getText().toString().trim().isEmpty()) name.setText(n);
        if (target.getText() == null || target.getText().toString().trim().isEmpty()) {
            if (isNew()) target.setText(n);
        }
    }

    private boolean isNew() { return rgMode.getCheckedRadioButtonId() == R.id.mode_new; }
    private boolean isPublic() { return isNew() && rgVis.getCheckedRadioButtonId() == R.id.vis_public; }

    private String host() {
        int id = rgHost.getCheckedRadioButtonId();
        if (id == R.id.host_gitlab) return "gitlab";
        if (id == R.id.host_bitbucket) return "bitbucket";
        if (id == R.id.host_other) return "other";
        return "github";
    }

    private void updateUi() {
        boolean isNew = isNew();
        String h = host();
        rgVis.setVisibility(isNew ? View.VISIBLE : View.GONE);
        chooseRepo.setVisibility(!isNew && h.equals("github") ? View.VISIBLE : View.GONE);
        if (isNew) {
            targetLayout.setHint(getString(h.equals("bitbucket") ? R.string.push_repo_name_bb : R.string.push_repo_name));
        } else {
            targetLayout.setHint(getString(R.string.push_repo_url));
        }
        if (isNew && h.equals("other")) rgHost.check(R.id.host_github);
    }

    // ------------------------------------------------------------ github repos ---

    private void chooseFromGithub() {
        final Context c = getApplicationContext();
        withTermuxPermission(() -> {
            try {
                TermuxBridge.Request r = new TermuxBridge.Request("gh", "repo", "list", "--limit", "100",
                        "--json", "nameWithOwner", "--jq", ".[].nameWithOwner").in(TermuxBridge.HOME);
                progress.setText(R.string.push_loading_repos);
                progress.setVisibility(View.VISIBLE);
                TermuxBridge.run(c, r, new TermuxBridge.Listener() {
                    @Override public void onOutput(String chunk) { }
                    @Override public void onFinished(int exitCode, String out) {
                        progress.setVisibility(View.GONE);
                        List<String> repos = new ArrayList<>();
                        for (String l : Util.stripAnsi(out).split("\n")) {
                            String t = l.trim();
                            if (t.matches("[A-Za-z0-9._-]+/[A-Za-z0-9._-]+")) repos.add(t);
                        }
                        if (repos.isEmpty()) {
                            Dialogs.message(PushActivity.this, getString(R.string.push_choose_repo), getString(R.string.push_no_repos));
                            return;
                        }
                        Dialogs.choice(PushActivity.this, getString(R.string.push_choose_repo), repos.toArray(new String[0]),
                                i -> target.setText("https://github.com/" + repos.get(i) + ".git"));
                    }
                    @Override public void onError(String message) {
                        progress.setVisibility(View.GONE);
                        Dialogs.message(PushActivity.this, getString(R.string.login_failed), message);
                    }
                });
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        });
    }

    // --------------------------------------------------------------- validate ---

    private String text(TextInputEditText t) { return t.getText() == null ? "" : t.getText().toString().trim(); }

    private void validateAndStart() {
        if (files.isEmpty() && tree == null && zip == null) {
            Util.toast(this, getString(R.string.err_pick_source));
            return;
        }
        if (text(name).isEmpty() || text(target).isEmpty()) {
            Util.toast(this, getString(R.string.err_required));
            return;
        }
        if (!text(branch).matches("[A-Za-z0-9._/-]+") || text(branch).contains("..") || text(branch).startsWith("-")) {
            Util.toast(this, getString(R.string.err_bad_branch));
            return;
        }
        if (text(msg).isEmpty()) {
            Util.toast(this, getString(R.string.err_required));
            return;
        }
        if (!isNew()) {
            String t = normalizedTarget();
            if (!Util.isSafeRemoteUrl(t)) {
                Util.toast(this, getString(R.string.err_bad_url));
                return;
            }
        } else {
            String t = text(target);
            boolean bb = host().equals("bitbucket");
            if (bb ? !t.matches("[A-Za-z0-9._-]+/[A-Za-z0-9._-]+") : !t.matches("[A-Za-z0-9._-]+")) {
                Util.toast(this, getString(bb ? R.string.err_bad_repo_bb : R.string.err_bad_repo));
                return;
            }
        }
        if (isPublic()) {
            Dialogs.confirm(this, getString(R.string.push_public), getString(R.string.confirm_public_push),
                    getString(R.string.continue_label), this::startPush);
        } else {
            startPush();
        }
    }

    /** "owner/repo" shortcut for existing repos on the three known hosts. */
    private String normalizedTarget() {
        String t = text(target);
        if (t.matches("[A-Za-z0-9._-]+/[A-Za-z0-9._-]+")) {
            switch (host()) {
                case "github": return "https://github.com/" + t + ".git";
                case "gitlab": return "https://gitlab.com/" + t + ".git";
                case "bitbucket": return "https://bitbucket.org/" + t + ".git";
                default: return t;
            }
        }
        return t;
    }

    // -------------------------------------------------------------------- run ---

    private void startPush() {
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            legacyStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        final Context app = getApplicationContext();
        final String projectName = Util.sanitizeName(text(name));
        final List<Uri> f = new ArrayList<>(files);
        final Uri t = tree;
        final Uri z = zip;
        start.setEnabled(false);
        progress.setText(R.string.push_packing);
        progress.setVisibility(View.VISIBLE);
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            java.io.File temp = null;
            try {
                Uri src = z;
                if (src == null) {
                    ZipBuilder.Result r = ZipBuilder.build(app, f, t);
                    temp = r.file;
                    src = Uri.fromFile(r.file);
                }
                final String file = ZipExchange.copyToDownloads(app, src, projectName + ".zip");
                main.post(() -> launch(projectName, file));
            } catch (Exception e) {
                main.post(() -> {
                    start.setEnabled(true);
                    progress.setVisibility(View.GONE);
                    Dialogs.message(PushActivity.this, getString(R.string.push_title), getString(R.string.err_copy_zip) + " " + e.getMessage());
                });
            } finally {
                if (temp != null) //noinspection ResultOfMethodCallIgnored
                    temp.delete();
            }
        }, "shipgo-pack").start();
    }

    private void launch(final String projectName, String zipFile) {
        start.setEnabled(true);
        progress.setVisibility(View.GONE);
        StringBuilder extras = new StringBuilder();
        if (((CheckBox) findViewById(R.id.cb_readme)).isChecked()) extras.append("readme,");
        if (((CheckBox) findViewById(R.id.cb_gitignore)).isChecked()) extras.append("gitignore,");
        if (((CheckBox) findViewById(R.id.cb_license)).isChecked()) extras.append("license,");
        String tgt = isNew() ? text(target) : normalizedTarget();
        try {
            TermuxBridge.Request r = TermuxBridge.script(this, "push-files.sh", TermuxBridge.HOME,
                    ZipExchange.termuxDir() + "/" + zipFile,
                    TermuxBridge.projectDir(projectName),
                    host(), isNew() ? "new" : "existing", tgt,
                    isPublic() ? "public" : "private", text(branch), text(msg), extras.toString());
            Run.go(this, getString(R.string.push_title), r, (code, out) -> {
                if (code == 0) {
                    new Prefs(this).addProject(projectName);
                    Util.toast(this, getString(R.string.push_done));
                }
            });
        } catch (Exception e) {
            Util.toast(this, String.valueOf(e.getMessage()));
        }
    }
}
