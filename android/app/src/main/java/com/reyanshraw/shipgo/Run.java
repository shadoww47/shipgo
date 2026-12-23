package com.reyanshraw.shipgo;

import android.content.Context;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

/** Glue between the UI and {@link ConsoleSheet}: checks Termux is ready, then streams the command. */
final class Run {
    private Run() {}

    static String workdir(Context c) {
        String p = new Prefs(c).currentProject();
        return p.isEmpty() ? TermuxBridge.HOME : TermuxBridge.projectDir(p);
    }

    static boolean hasProject(Fragment f) {
        if (new Prefs(f.requireContext()).currentProject().isEmpty()) {
            Dialogs.message(f.requireContext(), f.getString(R.string.no_project_title), f.getString(R.string.no_project_msg));
            return false;
        }
        return true;
    }

    static void go(final Fragment f, final String title, final TermuxBridge.Request req, final ConsoleSheet.OnDone done) {
        go((AppCompatActivity) f.requireActivity(), f.getParentFragmentManager(), title, req, done);
    }

    static void go(AppCompatActivity a, String title, TermuxBridge.Request req, ConsoleSheet.OnDone done) {
        go(a, a.getSupportFragmentManager(), title, req, done);
    }

    private static void go(final AppCompatActivity a, final FragmentManager fm, final String title,
                           final TermuxBridge.Request req, final ConsoleSheet.OnDone done) {
        final Context c = a.getApplicationContext();
        if (!TermuxBridge.isTermuxInstalled(c)) {
            Dialogs.message(a, a.getString(R.string.termux_missing_title), a.getString(R.string.err_termux_missing));
            return;
        }
        ((TermuxPermissionHost) a).withTermuxPermission(() -> {
            if (a.isFinishing() || a.isDestroyed()) return;
            ConsoleSheet.show(fm, title, req, (code, out) -> {
                if (code != 0 && (out.contains("No such file") || out.contains("not found"))
                        && out.contains("shipgo.sh")) {
                    Util.toast(c, c.getString(R.string.hint_install_shipgo));
                }
                Notifier.jobFinished(c, title, code);
                if (done != null) done.run(code, out);
            });
        });
    }

    /** Runs `shipgo <args>` inside the current project. */
    static void shipgo(Fragment f, String title, String... args) {
        if (!hasProject(f)) return;
        go(f, title, TermuxBridge.shipgo(workdir(f.requireContext()), args), null);
    }
}
