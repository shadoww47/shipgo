package com.reyanshraw.shipgo;

import android.os.Build;
import android.view.View;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

/** Optional biometric / device-credential lock. Re-locks 30 seconds after the app leaves the screen. */
final class AppLock {
    private static final long RELOCK_MS = 30_000;
    private static long leftAt = 0; // 0 = never unlocked in this process

    private AppLock() {}

    static int authenticators() {
        return Build.VERSION.SDK_INT >= 30
                ? BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL
                : BiometricManager.Authenticators.BIOMETRIC_WEAK;
    }

    static boolean available(android.content.Context c) {
        return BiometricManager.from(c).canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    static void markLeft() { leftAt = System.currentTimeMillis(); }

    /** Call from onCreate: blocks screenshots/recents thumbnails while the lock is enabled. */
    static void applySecureFlag(AppCompatActivity a) {
        if (new Prefs(a).biometricLock()) a.getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
    }

    /** Call from onStart. Shows the overlay and the prompt when needed. */
    static void check(final AppCompatActivity a, final View overlay, View unlockButton) {
        boolean enabled = new Prefs(a).biometricLock() && available(a);
        if (!enabled) {
            overlay.setVisibility(View.GONE);
            return;
        }
        boolean stillOpen = leftAt != 0 && System.currentTimeMillis() - leftAt < RELOCK_MS && overlay.getVisibility() != View.VISIBLE;
        if (stillOpen) return;
        overlay.setVisibility(View.VISIBLE);
        unlockButton.setOnClickListener(v -> prompt(a, overlay));
        prompt(a, overlay);
    }

    private static void prompt(final AppCompatActivity a, final View overlay) {
        BiometricPrompt.PromptInfo.Builder info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(a.getString(R.string.lock_title))
                .setSubtitle(a.getString(R.string.lock_subtitle))
                .setAllowedAuthenticators(authenticators());
        if (Build.VERSION.SDK_INT < 30) info.setNegativeButtonText(a.getString(android.R.string.cancel));
        BiometricPrompt p = new BiometricPrompt(a, ContextCompat.getMainExecutor(a), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                leftAt = System.currentTimeMillis();
                overlay.setVisibility(View.GONE);
            }
            @Override public void onAuthenticationError(int code, CharSequence msg) { /* overlay stays; user can retry */ }
        });
        p.authenticate(info.build());
    }
}
