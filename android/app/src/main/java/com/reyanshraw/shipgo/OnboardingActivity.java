package com.reyanshraw.shipgo;

import android.content.Intent;
import android.os.Bundle;
import android.widget.CheckBox;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

/** First-run screen: plain-language summary, links to the legal texts, explicit consent. */
public class OnboardingActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle b) {
        Style.apply(this);
        EdgeToEdge.enable(this);
        super.onCreate(b);
        setContentView(R.layout.activity_onboarding);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.onb_root), (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        final CheckBox agree = findViewById(R.id.onb_agree);
        final MaterialSwitch crash = findViewById(R.id.onb_crash);
        final MaterialButton go = findViewById(R.id.onb_continue);
        go.setEnabled(false);
        agree.setOnCheckedChangeListener((v, checked) -> go.setEnabled(checked));

        findViewById(R.id.onb_privacy).setOnClickListener(v -> LegalActivity.open(this, LegalActivity.PRIVACY));
        findViewById(R.id.onb_terms).setOnClickListener(v -> LegalActivity.open(this, LegalActivity.TERMS));

        go.setOnClickListener(v -> {
            Prefs p = new Prefs(this);
            p.setCrashReports(crash.isChecked());
            p.setConsentAccepted();
            startActivity(new Intent(this, MainActivity.class).putExtra(MainActivity.EXTRA_TAB, "settings"));
            finish();
        });
    }
}
