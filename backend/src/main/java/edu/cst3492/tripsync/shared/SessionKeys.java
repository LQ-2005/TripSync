package edu.cst3492.tripsync.shared;

/**
 * Session attribute names shared by the authentication mechanism, the API filter and the resources.
 */
public final class SessionKeys {

    public static final String ACCOUNT_ID = "tripsync.accountId";
    public static final String ADMIN = "tripsync.admin";
    public static final String CSRF = "tripsync.csrf";

    private SessionKeys() {
    }
}
