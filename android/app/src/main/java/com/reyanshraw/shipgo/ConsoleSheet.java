package com.reyanshraw.shipgo;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

/** Terminal-style bottom sheet that streams a Termux command's output live. */
public class ConsoleSheet extends BottomSheetDialogFragment {

    interface OnDone { void run(int exitCode, String output); }

    // The request is handed over in memory (it may carry stdin); it is never written to saved state.
    private static TermuxBridge.Request pendingRequest;
    private static String pendingTitle;
    private static OnDone pendingDone;

    static void show(FragmentManager fm, String title, TermuxBridge.Request req, @Nullable OnDone done) {
        pendingRequest = req;
        pendingTitle = title;
        pendingDone = done;
        new ConsoleSheet().show(fm, "console");
    }

    private TermuxBridge.Handle handle;
    private final StringBuilder text = new StringBuilder();
    private TextView out;
    private TextView status;
    private ScrollView scroll;
    private MaterialButton stop;
    private boolean finished;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle state) {
        View v = inf.inflate(R.layout.sheet_console, parent, false);
        ((TextView) v.findViewById(R.id.console_title)).setText(pendingTitle == null ? "" : pendingTitle);
        out = v.findViewById(R.id.console_out);
        status = v.findViewById(R.id.console_status);
        scroll = v.findViewById(R.id.console_scroll);
        stop = v.findViewById(R.id.console_stop);
        stop.setOnClickListener(b -> {
            if (!finished && handle != null) {
                handle.cancel();
                append("\n[stopped]\n");
                finish(-2);
            } else {
                dismissAllowingStateLoss();
            }
        });
        v.findViewById(R.id.console_copy).setOnClickListener(b -> {
            Util.copy(requireContext(), "ShipGo output", text.toString());
            Util.toast(requireContext(), getString(R.string.copied));
        });
        v.findViewById(R.id.console_share).setOnClickListener(b -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text.toString());
            startActivity(Intent.createChooser(i, getString(R.string.share)));
        });

        final TermuxBridge.Request req = pendingRequest;
        pendingRequest = null;
        if (req == null) {
            append(getString(R.string.err_unknown));
            finish(1);
        } else {
            status.setText(R.string.running);
            handle = TermuxBridge.run(requireContext(), req, new TermuxBridge.Listener() {
                @Override public void onOutput(String chunk) { append(chunk); }
                @Override public void onFinished(int exitCode, String fullOutput) { finish(exitCode); }
                @Override public void onError(String message) { append(message + "\n"); finish(-3); }
            });
        }
        return v;
    }

    @NonNull @Override
    public Dialog onCreateDialog(@Nullable Bundle state) {
        BottomSheetDialog d = (BottomSheetDialog) super.onCreateDialog(state);
        d.setOnShowListener(x -> {
            BottomSheetBehavior<?> b = d.getBehavior();
            b.setState(BottomSheetBehavior.STATE_EXPANDED);
            b.setSkipCollapsed(true);
        });
        return d;
    }

    private void append(String s) {
        if (out == null) return;
        text.append(Util.stripAnsi(s).replace("\r", ""));
        out.setText(text);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void finish(int code) {
        if (finished) return;
        finished = true;
        if (status == null || !isAdded()) return;
        if (code == 0) {
            status.setText(R.string.finished_ok);
            status.setTextColor(requireContext().getColor(R.color.console_ok));
        } else {
            status.setText(getString(R.string.finished_fail, code));
            status.setTextColor(requireContext().getColor(R.color.console_err));
        }
        stop.setText(R.string.close);
        OnDone d = pendingDone;
        pendingDone = null;
        if (d != null) d.run(code, text.toString());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (!finished && handle != null) handle.cancel();
        out = null;
        status = null;
        scroll = null;
    }
}
