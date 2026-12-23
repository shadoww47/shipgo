package com.reyanshraw.shipgo;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;

/** Browse the project's folders and open text files in the editor. */
public class FilesActivity extends BrowseActivity {
    private String rel = "";

    @Override int titleRes() { return R.string.explore_files; }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (rel.isEmpty()) {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                } else {
                    up();
                }
            }
        });
    }

    private void up() {
        int i = rel.lastIndexOf('/');
        rel = i < 0 ? "" : rel.substring(0, i);
        load();
    }

    @Override
    void load() {
        toolbar.setTitle("/" + rel);
        setButtons(rel.isEmpty() ? null : getString(R.string.f_up), getString(R.string.f_new), null);
        btn1.setOnClickListener(v -> up());
        btn2.setOnClickListener(v -> newFile());
        try {
            quiet(TermuxBridge.script(this, "files-ls.sh", workdir(), rel), (code, out) -> {
                clearList();
                if (code != 0) { addNote(out.trim()); return; }
                for (String line : out.split("\n")) {
                    final String n = line.trim();
                    if (n.isEmpty()) continue;
                    if (n.endsWith("/")) {
                        final String dir = n.substring(0, n.length() - 1);
                        addRow(R.drawable.ic_folder_o, dir, null, v -> { rel = rel.isEmpty() ? dir : rel + "/" + dir; load(); });
                    } else {
                        addRow(R.drawable.ic_file, n, null, v -> openFile(rel.isEmpty() ? n : rel + "/" + n, false));
                    }
                }
                if (list.getChildCount() == 0) addNote(getString(R.string.f_empty));
            });
        } catch (Exception e) {
            showStatus(String.valueOf(e.getMessage()));
        }
    }

    private void openFile(String path, boolean isNew) {
        startActivity(new Intent(this, EditorActivity.class)
                .putExtra(EditorActivity.EXTRA_PATH, path)
                .putExtra(EditorActivity.EXTRA_NEW, isNew));
    }

    private void newFile() {
        final Context c = this;
        Dialogs.input(c, getString(R.string.f_new), getString(R.string.hint_file_name), false, false, n -> {
            if (!Util.isSafeRelPath(n)) { Util.toast(c, getString(R.string.err_bad_path)); return; }
            openFile(rel.isEmpty() ? n : rel + "/" + n, true);
        });
    }
}
