package com.reyanshraw.shipgo;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Shows a bundled legal document (offline, JavaScript off). */
public class LegalActivity extends AppCompatActivity {
    static final String PRIVACY = "privacy";
    static final String TERMS = "terms";
    static final String SECURITY = "security";
    static final String DISCLAIMER = "disclaimer";
    private static final String EXTRA_DOC = "doc";

    static void open(Context c, String doc) {
        c.startActivity(new Intent(c, LegalActivity.class).putExtra(EXTRA_DOC, doc));
    }

    @Override
    protected void onCreate(Bundle b) {
        Style.apply(this);
        EdgeToEdge.enable(this);
        super.onCreate(b);
        setContentView(R.layout.activity_legal);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.legal_root), (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        String doc = getIntent().getStringExtra(EXTRA_DOC);
        if (doc == null || !doc.matches("[a-z]+")) doc = PRIVACY;

        Toolbar tb = findViewById(R.id.legal_toolbar);
        setSupportActionBar(tb);
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> finish());
        int title;
        switch (doc) {
            case TERMS: title = R.string.legal_terms; break;
            case SECURITY: title = R.string.legal_security; break;
            case DISCLAIMER: title = R.string.legal_disclaimer; break;
            default: title = R.string.legal_privacy;
        }
        tb.setTitle(title);

        WebView w = findViewById(R.id.legal_web);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(false);
        s.setBlockNetworkLoads(true);
        s.setAllowContentAccess(false);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                Util.openUrl(LegalActivity.this, u.toString());
                return true;
            }
        });
        w.loadUrl("file:///android_asset/legal/" + doc + ".html");
    }
}
