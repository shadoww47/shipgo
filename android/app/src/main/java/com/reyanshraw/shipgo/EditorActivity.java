package com.reyanshraw.shipgo;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Plain-text editor for one project file. Saves through Termux; can commit just this file. */
public class EditorActivity extends AppCompatActivity implements TermuxPermissionHost {
    static final String EXTRA_PATH = "path";
    static final String EXTRA_NEW = "new";

    private EditText text;
    private TextView status;
    private String path;
    private boolean dirty;
    private boolean readOnly;
    private Runnable afterPermission;
    private ActivityResultLauncher<String> permissionLauncher;

    @Override
    protected void onCreate(Bundle b) {
        Style.apply(this);
        EdgeToEdge.enable(this);
        super.onCreate(b);
        AppLock.applySecureFlag(this);
        setContentView(R.layout.activity_editor);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.editor_root), (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        permissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Runnable r = afterPermission;
            afterPermission = null;
            if (granted && r != null) r.run();
        });

        path = getIntent().getStringExtra(EXTRA_PATH);
        if (path == null || !Util.isSafeRelPath(path) || new Prefs(this).currentProject().isEmpty()) {
            finish();
            return;
        }
        Toolbar tb = findViewById(R.id.editor_toolbar);
        setSupportActionBar(tb);
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        tb.setTitle(path);
        text = findViewById(R.id.editor_text);
        status = findViewById(R.id.editor_status);

        text.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) { dirty = true; }
        });
        findViewById(R.id.editor_save).setOnClickListener(v -> save(null));
        findViewById(R.id.editor_commit).setOnClickListener(v -> saveAndCommit());
        findViewById(R.id.editor_delete).setOnClickListener(v -> delete());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (dirty && !readOnly) {
                    Dialogs.confirm(EditorActivity.this, getString(R.string.e_discard_title), getString(R.string.e_discard_msg),
                            getString(R.string.e_discard), () -> { dirty = false; finish(); });
                } else {
                    finish();
                }
            }
        });

        if (getIntent().getBooleanExtra(EXTRA_NEW, false)) {
            dirty = false;
        } else {
            withTermuxPermission(this::loadFile);
        }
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
            permissionLauncher.launch(TermuxBridge.PERMISSION);
        }
    }

    private void setStatus(String s) {
        status.setText(s);
        status.setVisibility(s == null || s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void loadFile() {
        setStatus(getString(R.string.loading));
        try {
            TermuxBridge.run(getApplicationContext(), TermuxBridge.script(this, "files-read.sh", Run.workdir(this), path), new TermuxBridge.Listener() {
                @Override public void onOutput(String chunk) { }
                @Override public void onFinished(int exitCode, String out) {
                    if (isDestroyed()) return;
                    setStatus("");
                    String o = Util.stripAnsi(out);
                    if (exitCode != 0) { setStatus(o.trim()); lock(); return; }
                    if (o.startsWith("@@BINARY@@")) { setStatus(getString(R.string.e_binary)); lock(); return; }
                    if (o.startsWith("@@TOOBIG@@")) { setStatus(getString(R.string.e_toobig)); lock(); return; }
                    text.setText(o);
                    dirty = false;
                }
                @Override public void onError(String message) { if (!isDestroyed()) setStatus(message); }
            });
        } catch (Exception e) {
            setStatus(String.valueOf(e.getMessage()));
        }
    }

    private void lock() {
        readOnly = true;
        text.setEnabled(false);
        findViewById(R.id.editor_save).setEnabled(false);
        findViewById(R.id.editor_commit).setEnabled(false);
    }

    private void save(final Runnable after) {
        if (readOnly) return;
        final Context c = this;
        withTermuxPermission(() -> {
            try {
                TermuxBridge.Request r = TermuxBridge.script(c, "files-write.sh", Run.workdir(c), path).withStdin(text.getText().toString());
                setStatus(getString(R.string.e_saving));
                TermuxBridge.run(getApplicationContext(), r, new TermuxBridge.Listener() {
                    @Override public void onOutput(String chunk) { }
                    @Override public void onFinished(int exitCode, String out) {
                        if (isDestroyed()) return;
                        if (exitCode == 0) {
                            dirty = false;
                            setStatus("");
                            Util.toast(c, getString(R.string.saved));
                            if (after != null) after.run();
                        } else {
                            setStatus(Util.stripAnsi(out).trim());
                        }
                    }
                    @Override public void onError(String message) { if (!isDestroyed()) setStatus(message); }
                });
            } catch (Exception e) {
                setStatus(String.valueOf(e.getMessage()));
            }
        });
    }

    private void saveAndCommit() {
        final String def = getString(R.string.e_default_msg, path.substring(path.lastIndexOf('/') + 1));
        Dialogs.input(this, getString(R.string.save_commit), getString(R.string.hint_commit_msg) + " (" + def + ")", true, false, msg -> {
            final String m = msg.isEmpty() ? def : msg;
            save(() -> {
                String script = "git add -- \"$1\" && bash \"$HOME/.shipgo/bin/shipgo.sh\" --yes commit -m \"$2\"";
                TermuxBridge.Request r = new TermuxBridge.Request("bash", "-c", script, "commit-one", path, m).in(Run.workdir(this));
                Run.go(this, getString(R.string.save_commit), r, null);
            });
        });
    }

    private void delete() {
        Dialogs.confirm(this, getString(R.string.delete), getString(R.string.confirm_delete_file, path), getString(R.string.delete), () -> {
            try {
                Run.go(this, getString(R.string.delete), TermuxBridge.script(this, "files-rm.sh", Run.workdir(this), path), (code, o) -> {
                    if (code == 0) { dirty = false; finish(); }
                });
            } catch (Exception e) {
                Util.toast(this, String.valueOf(e.getMessage()));
            }
        });
    }
}
