package com.gaze.account;

public enum AccountStatus {
    ACTIVE,
    /** Hidden by the user, who can still sign in. */
    PAUSED,
    SUSPENDED,
    BANNED;

    boolean canUseTheApp() {
        return this == ACTIVE || this == PAUSED;
    }
}
