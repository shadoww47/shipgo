package com.reyanshraw.shipgo;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity implements TermuxPermissionHost {
    static final String EXTRA_TAB = "tab";

    private ActivityResultLauncher<String> permissionLauncher;
    private Runnable afterPermission;
    private BottomNavigationView nav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Style.apply(this);
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        AppLock.applySecureFlag(this);

        if (!new Prefs(this).consentAccepted()) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        permissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Runnable r = afterPermission;
            afterPermission = null;
            if (granted) {
                if (r != null) r.run();
            } else {
                Dialogs.message(this, getString(R.string.termux_perm_title), getString(R.string.err_termux_permission));
            }
        });

        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        nav = findViewById(R.id.nav);
        nav.setOnItemSelectedListener(item -> {
            show(item.getItemId());
            return true;
        });
        if (savedInstanceState == null) {
            nav.setSelectedItemId(tabFor(getIntent()));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        View overlay = findViewById(R.id.lock_overlay);
        if (overlay != null) AppLock.check(this, overlay, findViewById(R.id.lock_button));
    }

    @Override
    protected void onStop() {
        super.onStop();
        AppLock.markLeft();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (nav != null) nav.setSelectedItemId(tabFor(intent));
    }

    private static int tabFor(Intent i) {
        String t = i == null ? null : i.getStringExtra(EXTRA_TAB);
        if ("account".equals(t)) return R.id.nav_account;
        if ("settings".equals(t)) return R.id.nav_settings;
        return R.id.nav_dashboard;
    }

    private void show(int id) {
        Fragment f;
        if (id == R.id.nav_actions) f = new ActionsFragment();
        else if (id == R.id.nav_projects) f = new ProjectsFragment();
        else if (id == R.id.nav_account) f = new AccountFragment();
        else if (id == R.id.nav_settings) f = new SettingsFragment();
        else f = new DashboardFragment();
        getSupportFragmentManager().beginTransaction().replace(R.id.container, f).commitAllowingStateLoss();
    }

    /** Runs {@code r} once Termux's RUN_COMMAND permission is granted (asking if needed). */
    @Override
    public void withTermuxPermission(Runnable r) {
        if (TermuxBridge.hasPermission(this)) {
            r.run();
        } else {
            afterPermission = r;
            permissionLauncher.launch(TermuxBridge.PERMISSION);
        }
    }

    void selectTab(int menuId) {
        if (nav != null) nav.setSelectedItemId(menuId);
    }
}
