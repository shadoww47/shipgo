package com.reyanshraw.shipgo;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

/** Shared shell for the list screens (history, branches, issues, files). */
abstract class BrowseActivity extends AppCompatActivity implements TermuxPermissionHost {
    static final String US = "\u001f";

    interface Result { void on(int exitCode, String output); }

    protected LinearLayout list;
    protected TextView status;
    protected Toolbar toolbar;
    protected MaterialButton btn1;
    protected MaterialButton btn2;
    protected MaterialButton btn3;
    private View bar;
    private Runnable afterPermission;
    private ActivityResultLauncher<String> permissionLauncher;
    private boolean permissionAsked;

    abstract int titleRes();

    /** (Re)load the list. Called when the screen becomes visible and Termux is usable. */
    abstract void load();

    @Override
    protected void onCreate(Bundle b) {
        Style.apply(this);
        EdgeToEdge.enable(this);
        super.onCreate(b);
        AppLock.applySecureFlag(this);
        setContentView(R.layout.activity_browse);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.browse_root), (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        toolbar = findViewById(R.id.browse_toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_back);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        toolbar.setTitle(titleRes());
        list = findViewById(R.id.browse_list);
        status = findViewById(R.id.browse_status);
        bar = findViewById(R.id.browse_bar);
        btn1 = findViewById(R.id.browse_btn1);
        btn2 = findViewById(R.id.browse_btn2);
        btn3 = findViewById(R.id.browse_btn3);

        permissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Runnable r = afterPermission;
            afterPermission = null;
            if (granted && r != null) r.run();
            else if (!granted) showStatus(getString(R.string.err_termux_permission));
        });

        if (new Prefs(this).currentProject().isEmpty()) {
            Util.toast(this, getString(R.string.no_project_msg));
            finish();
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
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        if (TermuxBridge.hasPermission(this)) {
            load();
        } else if (!permissionAsked) {
            permissionAsked = true;
            withTermuxPermission(this::load);
        }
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

    // ---- helpers for subclasses ----

    protected String workdir() { return Run.workdir(this); }

    protected void setButtons(String a, String b, String c) {
        setBtn(btn1, a);
        setBtn(btn2, b);
        setBtn(btn3, c);
        bar.setVisibility(a == null && b == null && c == null ? View.GONE : View.VISIBLE);
    }

    private void setBtn(MaterialButton m, String text) {
        m.setVisibility(text == null ? View.GONE : View.VISIBLE);
        if (text != null) m.setText(text);
    }

    protected void showStatus(String s) {
        status.setText(s);
        status.setVisibility(s == null || s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Runs a command without a console and returns its output (ANSI removed) on the main thread. */
    protected void quiet(TermuxBridge.Request r, final Result cb) {
        showStatus(getString(R.string.loading));
        TermuxBridge.run(getApplicationContext(), r, new TermuxBridge.Listener() {
            @Override public void onOutput(String chunk) { }
            @Override public void onFinished(int exitCode, String out) {
                if (isDestroyed()) return;
                showStatus("");
                cb.on(exitCode, Util.stripAnsi(out));
            }
            @Override public void onError(String message) {
                if (!isDestroyed()) showStatus(message);
            }
        });
    }

    protected void console(String title, TermuxBridge.Request r, ConsoleSheet.OnDone done) {
        Run.go(this, title, r, done);
    }

    protected void clearList() { list.removeAllViews(); }

    protected void addRow(String title, String sub, View.OnClickListener l) {
        addRow(0, title, sub, l);
    }

    protected void addRow(int icon, String title, String sub, View.OnClickListener l) {
        View r = getLayoutInflater().inflate(R.layout.item_row, list, false);
        ((TextView) r.findViewById(R.id.row_title)).setText(title);
        TextView s = r.findViewById(R.id.row_sub);
        if (sub == null || sub.isEmpty()) s.setVisibility(View.GONE);
        else s.setText(sub);
        if (icon != 0) {
            android.widget.ImageView iv = r.findViewById(R.id.row_icon);
            iv.setImageResource(icon);
            iv.setVisibility(View.VISIBLE);
        }
        r.setOnClickListener(l);
        list.addView(r);
    }

    protected void addNote(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setPadding(0, 24, 0, 24);
        list.addView(t);
    }
}
