package com.reyanshraw.shipgo;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Receives shipgo://oauth/callback after the GitHub web login and finishes the sign-in. */
public class OAuthRedirectActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        final Context app = getApplicationContext();
        boolean ours = GitHubAuth.handleRedirect(app, i == null ? null : i.getData(), new GitHubAuth.Callback() {
            @Override public void onProgress(String message) { }
            @Override public void onDone(String login) { Util.toast(app, app.getString(R.string.login_ok, login)); }
            @Override public void onError(String message) { Util.toast(app, message); }
        });
        if (ours) {
            startActivity(new Intent(this, MainActivity.class)
                    .putExtra(MainActivity.EXTRA_TAB, "account")
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }
        finish();
    }
}
