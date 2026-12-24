package edu.cst3492.tripsync.shared;

import jakarta.enterprise.context.RequestScoped;

/**
 * Identity of the caller for the current request. The server decides identity; client supplied
 * roles are never trusted.
 */
@RequestScoped
public class RequestContext {

    private Long accountId;
    private boolean admin;
    private boolean authenticated;

    public void establish(long accountId, boolean admin) {
        this.accountId = accountId;
        this.admin = admin;
        this.authenticated = true;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public Long accountId() {
        return accountId;
    }

    public boolean isAdmin() {
        return admin;
    }
}
