package edu.cst3492.tripsync.shared;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.ext.Provider;
import java.lang.reflect.Method;

/**
 * Enforces the two request wide rules of the contract: every non GET operation carries the current
 * CSRF token, and every operation that is not marked public requires an authenticated session.
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class ApiFilter implements ContainerRequestFilter {

    @Context
    private HttpServletRequest request;

    @Context
    private ResourceInfo resourceInfo;

    @Override
    public void filter(ContainerRequestContext context) {
        String method = context.getMethod();
        if (!"GET".equals(method) && !"HEAD".equals(method) && !"OPTIONS".equals(method)) {
            validateCsrf(context);
        }

        RequestContext identity = CDI.current().select(RequestContext.class).get();
        // Identity comes straight from the server side session. The container security context is
        // deliberately not used: switching account invalidates the old session and starts a new
        // one, and a cached container identity would keep the previous account alive.
        HttpSession current = request.getSession(false);
        Object accountId = current == null ? null : current.getAttribute(SessionKeys.ACCOUNT_ID);
        if (accountId instanceof Long id) {
            boolean admin = Boolean.TRUE.equals(current.getAttribute(SessionKeys.ADMIN));
            identity.establish(id, admin);
        }

        if (!identity.isAuthenticated() && !isPublic()) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Sign in to continue.");
        }
    }

    private void validateCsrf(ContainerRequestContext context) {
        HttpSession session = request.getSession(false);
        Object expected = session == null ? null : session.getAttribute(SessionKeys.CSRF);
        String provided = context.getHeaderString("X-CSRF-Token");
        if (!(expected instanceof String token) || provided == null || !token.equals(provided)) {
            throw ApiException.forbidden("CSRF_INVALID", "Provide the current CSRF token.");
        }
    }

    private boolean isPublic() {
        if (resourceInfo == null) {
            return false;
        }
        Method method = resourceInfo.getResourceMethod();
        if (method != null && method.isAnnotationPresent(PublicEndpoint.class)) {
            return true;
        }
        Class<?> type = resourceInfo.getResourceClass();
        return type != null && type.isAnnotationPresent(PublicEndpoint.class);
    }
}
