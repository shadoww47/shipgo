package com.reyanshraw.shipgo;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Termux setup, appearance, OAuth app, privacy controls, legal texts and data deletion. */
public class SettingsFragment extends Fragment {
    private static final String ENABLE_CMD =
            "mkdir -p ~/.termux && grep -qs '^allow-external-apps' ~/.termux/termux.properties || echo 'allow-external-apps = true' >> ~/.termux/termux.properties; termux-reload-settings";

    private LinearLayout list;
    private LayoutInflater inflater;

    private final ActivityResultLauncher<String> exportLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri == null) return;
                try (OutputStream o = requireContext().getContentResolver().openOutputStream(uri)) {
                    o.write(new Prefs(requireContext()).exportJson().getBytes(StandardCharsets.UTF_8));
                    Util.toast(requireContext(), getString(R.string.saved));
                } catch (Exception e) {
                    Util.toast(requireContext(), String.valueOf(e.getMessage()));
                }
            });

    private final ActivityResultLauncher<String[]> importLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
                    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0 && b.size() < 1_000_000) b.write(buf, 0, n);
                    new Prefs(requireContext()).importJson(new String(b.toByteArray(), StandardCharsets.UTF_8));
                    Util.toast(requireContext(), getString(R.string.imported));
                    build();
                } catch (Exception e) {
                    Util.toast(requireContext(), getString(R.string.err_bad_settings_file));
                }
            });

    private final ActivityResultLauncher<String> notifyPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) {
                    new Prefs(requireContext()).setNotifyJobs(false);
                    build();
                }
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup p, @Nullable Bundle s) {
        inflater = inf;
        View v = inf.inflate(R.layout.fragment_list, p, false);
        list = v.findViewById(R.id.list);
        return v;
    }

    @Override
    public void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        if (!isAdded()) return;
        list.removeAllViews();
        final Context c = requireContext();
        final Prefs prefs = new Prefs(c);

        // ---- Termux ----
        header(R.string.set_termux);
        boolean installed = TermuxBridge.isTermuxInstalled(c);
        boolean perm = TermuxBridge.hasPermission(c);
        info(getString(R.string.termux_status, getString(installed ? R.string.yes : R.string.no), getString(perm ? R.string.yes : R.string.no)));
        row(R.string.set_step1, R.string.set_step1_s, v -> {
            Util.copy(c, "Termux command", ENABLE_CMD);
            Util.toast(c, getString(R.string.copied_paste_termux));
            TermuxBridge.openTermux(c);
        });
        row(R.string.set_step2, R.string.set_step2_s, v ->
                ((MainActivity) requireActivity()).withTermuxPermission(() -> Util.toast(c, getString(R.string.perm_granted))));
        row(R.string.set_step3, R.string.set_step3_s, v -> installBackend());
        row(R.string.set_step4, R.string.set_step4_s, v -> ((MainActivity) requireActivity()).withTermuxPermission(() -> {
            try {
                TermuxBridge.openSession(c, "storage.sh");
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        }));
        row(R.string.set_update, R.string.set_update_s, v -> {
            try {
                Run.go(this, getString(R.string.set_update), TermuxBridge.install(c), null);
            } catch (Exception e) {
                Util.toast(c, String.valueOf(e.getMessage()));
            }
        });

        // ---- Appearance ----
        header(R.string.set_appearance);
        String[] themes = {getString(R.string.theme_system), getString(R.string.theme_light), getString(R.string.theme_dark)};
        row(getString(R.string.set_theme), themes[prefs.themeMode()], v ->
                Dialogs.choice(c, getString(R.string.set_theme), themes, i -> {
                    prefs.setThemeMode(i);
                    ShipGoApp.applyThemeMode(i);
                    build();
                }));
        boolean dyn = DynamicColors.isDynamicColorAvailable();
        switchRow(getString(R.string.set_dynamic), getString(dyn ? R.string.set_dynamic_s : R.string.set_dynamic_na), prefs.dynamicColor(), dyn, on -> {
            prefs.setDynamicColor(on);
            Util.toast(c, getString(R.string.restart_to_apply));
        });

        String[] styles = {getString(R.string.style_clean), getString(R.string.style_friendly)};
        row(getString(R.string.set_style), styles[prefs.styleMode()], v ->
                Dialogs.choice(c, getString(R.string.set_style), styles, i -> {
                    prefs.setStyleMode(i);
                    requireActivity().recreate();
                }));

        // ---- GitHub OAuth app ----
        header(R.string.set_oauth);
        String cid = prefs.clientId();
        row(getString(R.string.set_client_id), cid.isEmpty() ? getString(R.string.not_set) : cid, v ->
                Dialogs.input(c, getString(R.string.set_client_id), "Iv1.xxxxxxxx", true, false, val -> {
                    prefs.setClientId(val);
                    build();
                }));
        boolean hasSecret = new SecureStore(c).get(SecureStore.CLIENT_SECRET) != null;
        row(getString(R.string.set_client_secret), getString(hasSecret ? R.string.set_secret_stored : R.string.set_secret_none), v ->
                Dialogs.input(c, getString(R.string.set_client_secret), getString(R.string.hint_secret), true, true, val -> {
                    SecureStore st = new SecureStore(c);
                    if (val.isEmpty()) st.remove(SecureStore.CLIENT_SECRET);
                    else st.put(SecureStore.CLIENT_SECRET, val);
                    build();
                }));
        row(R.string.set_oauth_help, R.string.set_oauth_help_s, v -> Util.openUrl(c, "https://github.com/settings/developers"));

        // ---- Privacy ----
        header(R.string.set_privacy);
        info(getString(R.string.privacy_summary));
        switchRow(getString(R.string.set_crash), getString(R.string.set_crash_s), prefs.crashReports(), true, prefs::setCrashReports);
        row(R.string.set_share_crash, R.string.set_share_crash_s, v -> shareCrash());
        row(R.string.set_export, R.string.set_export_s, v -> exportLauncher.launch("shipgo-settings.json"));
        row(R.string.set_import, R.string.set_import_s, v -> importLauncher.launch(new String[] {"application/json", "text/plain"}));

        // ---- Security and notifications ----
        header(R.string.set_security);
        final boolean bio = AppLock.available(c);
        switchRow(getString(R.string.set_biometric), getString(bio ? R.string.set_biometric_s : R.string.set_biometric_na),
                prefs.biometricLock() && bio, bio, on -> {
                    prefs.setBiometricLock(on);
                    Util.toast(c, getString(R.string.restart_to_apply));
                });
        switchRow(getString(R.string.set_notify), getString(R.string.set_notify_s), prefs.notifyJobs(), true, on -> {
            prefs.setNotifyJobs(on);
            if (on && android.os.Build.VERSION.SDK_INT >= 33 && !Notifier.canPost(c)) {
                notifyPermission.launch("android.permission.POST_NOTIFICATIONS");
            }
        });
        info(getString(R.string.set_widget_hint));

        // ---- Legal ----
        header(R.string.set_legal);
        row(R.string.legal_privacy, R.string.legal_privacy_s, v -> LegalActivity.open(c, LegalActivity.PRIVACY));
        row(R.string.legal_terms, R.string.legal_terms_s, v -> LegalActivity.open(c, LegalActivity.TERMS));
        row(R.string.legal_security, R.string.legal_security_s, v -> LegalActivity.open(c, LegalActivity.SECURITY));
        row(R.string.legal_disclaimer, R.string.legal_disclaimer_s, v -> LegalActivity.open(c, LegalActivity.DISCLAIMER));

        // ---- Data ----
        header(R.string.set_data);
        row(R.string.set_delete_all, R.string.set_delete_all_s, v ->
                Dialogs.confirm(c, getString(R.string.set_delete_all), getString(R.string.confirm_delete_all), getString(R.string.delete), this::deleteAll));

        // ---- About ----
        header(R.string.set_about);
        row(getString(R.string.app_name) + " " + BuildConfig.VERSION_NAME, getString(R.string.about_s), v -> Util.openUrl(c, BuildConfig.REPO_URL));
    }

    private void installBackend() {
        final Context c = requireContext();
        try {
            String body = Util.readAssetText(c, "termux/setup.sh") + "\n" + Util.readAssetText(c, "termux/install.sh");
            byte[] sh = Util.readAsset(c, "termux/shipgo.sh");
            String b64 = android.util.Base64.encodeToString(Util.gzip(sh), android.util.Base64.NO_WRAP);
            TermuxBridge.Request r = new TermuxBridge.Request("bash", "-c", body, "setup", b64).in(TermuxBridge.HOME);
            Run.go(this, getString(R.string.set_step3), r, null);
        } catch (Exception e) {
            Util.toast(c, String.valueOf(e.getMessage()));
        }
    }

    private void shareCrash() {
        Context c = requireContext();
        File f = CrashLog.file(c);
        if (!f.isFile()) {
            Util.toast(c, getString(R.string.no_crash));
            return;
        }
        try {
            File dir = new File(c.getCacheDir(), "shared");
            if (!dir.isDirectory()) dir.mkdirs();
            File out = new File(dir, "shipgo-crash.txt");
            try (java.io.FileInputStream in = new java.io.FileInputStream(f); FileOutputStream o = new FileOutputStream(out)) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
            }
            Uri uri = FileProvider.getUriForFile(c, c.getPackageName() + ".files", out);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, getString(R.string.set_share_crash)));
        } catch (Exception e) {
            Util.toast(c, String.valueOf(e.getMessage()));
        }
    }

    private void deleteAll() {
        final Context c = requireContext().getApplicationContext();
        final Runnable wipeLocal = () -> {
            new SecureStore(c).wipe();
            new Prefs(c).clearAll();
            CrashLog.file(c).delete();
            WidgetData.clear(c);
            File shared = new File(c.getCacheDir(), "shared");
            File[] fs = shared.listFiles();
            if (fs != null) for (File f : fs) f.delete();
            Intent i = new Intent(c, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            c.startActivity(i);
        };
        if (!TermuxBridge.isTermuxInstalled(c) || !TermuxBridge.hasPermission(c)) {
            wipeLocal.run();
            return;
        }
        try {
            TermuxBridge.run(c, TermuxBridge.script(c, "wipe.sh", TermuxBridge.HOME), new TermuxBridge.Listener() {
                @Override public void onOutput(String chunk) { }
                @Override public void onFinished(int exitCode, String out) { wipeLocal.run(); }
                @Override public void onError(String message) { wipeLocal.run(); }
            });
        } catch (Exception e) {
            wipeLocal.run();
        }
    }

    // ---- row helpers ----
    private void header(int title) {
        TextView t = (TextView) inflater.inflate(R.layout.item_header, list, false);
        t.setText(title);
        list.addView(t);
    }

    private void info(String text) {
        TextView t = new TextView(requireContext());
        t.setText(text);
        t.setPadding(0, 8, 0, 16);
        list.addView(t);
    }

    private void row(int title, int sub, View.OnClickListener l) {
        row(iconFor(title), getString(title), getString(sub), l);
    }

    private static int iconFor(int t) {
        if (t == R.string.legal_privacy || t == R.string.legal_security) return R.drawable.ic_shield;
        if (t == R.string.legal_terms || t == R.string.legal_disclaimer) return R.drawable.ic_file;
        if (t == R.string.set_export) return R.drawable.ic_export;
        if (t == R.string.set_import) return R.drawable.ic_import;
        if (t == R.string.set_delete_all) return R.drawable.ic_trash;
        if (t == R.string.set_update) return R.drawable.ic_sync;
        if (t == R.string.set_oauth_help) return R.drawable.ic_link;
        if (t == R.string.set_share_crash) return R.drawable.ic_open;
        if (t == R.string.set_step1 || t == R.string.set_step2 || t == R.string.set_step4) return R.drawable.ic_terminal;
        if (t == R.string.set_step3) return R.drawable.ic_import;
        return R.drawable.ic_info;
    }

    private void row(String title, String sub, View.OnClickListener l) {
        row(0, title, sub, l);
    }

    private void row(int icon, String title, String sub, View.OnClickListener l) {
        View r = inflater.inflate(R.layout.item_row, list, false);
        if (icon != 0) {
            android.widget.ImageView iv = r.findViewById(R.id.row_icon);
            iv.setImageResource(icon);
            iv.setVisibility(View.VISIBLE);
        }
        ((TextView) r.findViewById(R.id.row_title)).setText(title);
        ((TextView) r.findViewById(R.id.row_sub)).setText(sub);
        r.setOnClickListener(l);
        list.addView(r);
    }

    private interface BoolCallback { void on(boolean value); }

    private void switchRow(String title, String sub, boolean checked, boolean enabled, final BoolCallback cb) {
        View r = inflater.inflate(R.layout.item_row, list, false);
        ((TextView) r.findViewById(R.id.row_title)).setText(title);
        ((TextView) r.findViewById(R.id.row_sub)).setText(sub);
        final MaterialSwitch sw = r.findViewById(R.id.row_switch);
        sw.setVisibility(View.VISIBLE);
        sw.setChecked(checked);
        sw.setEnabled(enabled);
        sw.setOnCheckedChangeListener((b, on) -> cb.on(on));
        r.setOnClickListener(v -> { if (enabled) sw.toggle(); });
        list.addView(r);
    }
}
