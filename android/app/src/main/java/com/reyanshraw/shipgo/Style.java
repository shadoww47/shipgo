package com.reyanshraw.shipgo;

import android.app.Activity;

/** Applies the user's visual style (0 = clean, 1 = friendly) before an activity inflates its views. */
final class Style {
    private Style() {}

    /** Call BEFORE super.onCreate(). */
    static void apply(Activity a) {
        if (new Prefs(a).styleMode() == 1) a.setTheme(R.style.Theme_ShipGo_Friendly);
    }
}
