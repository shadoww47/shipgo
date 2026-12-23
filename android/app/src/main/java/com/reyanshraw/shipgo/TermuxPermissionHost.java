package com.reyanshraw.shipgo;

/** Implemented by activities that can ask for Termux's RUN_COMMAND permission before running something. */
interface TermuxPermissionHost {
    void withTermuxPermission(Runnable r);
}
