package com.reyanshraw.shipgo;

import android.content.Context;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Tiny wrappers around Material dialogs. */
final class Dialogs {
    private Dialogs() {}

    interface TextCallback { void onText(String value); }
    interface IndexCallback { void onIndex(int index); }

    static void input(Context c, String title, String hint, boolean optional, boolean secret, TextCallback cb) {
        final EditText et = new EditText(c);
        et.setHint(hint);
        et.setSingleLine(true);
        et.setInputType(secret
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD)
                : InputType.TYPE_CLASS_TEXT);
        FrameLayout box = new FrameLayout(c);
        int pad = (int) (20 * c.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(et);
        new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setView(box)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String v = et.getText().toString().trim();
                    if (v.isEmpty() && !optional) {
                        Util.toast(c, c.getString(R.string.err_required));
                        return;
                    }
                    cb.onText(v);
                })
                .show();
    }

    static void choice(Context c, String title, String[] labels, IndexCallback cb) {
        new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setItems(labels, (d, which) -> cb.onIndex(which))
                .show();
    }

    static void confirm(Context c, String title, String message, String positive, Runnable ok) {
        new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(positive, (d, w) -> ok.run())
                .show();
    }

    static void message(Context c, String title, String message) {
        new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
