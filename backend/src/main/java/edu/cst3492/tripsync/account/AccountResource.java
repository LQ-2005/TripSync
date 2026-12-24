package edu.cst3492.tripsync.account;

import edu.cst3492.tripsync.media.MediaService;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.PublicEndpoint;
import edu.cst3492.tripsync.shared.SessionKeys;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.trip.TripService;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * M01 endpoints: session bootstrap, verification codes, registration, password reset and profile.
 * Field names follow the schemas in openapi.json.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AccountResource {

    public static class Code {
        public String email;
        public String purpose;
    }

    public static class Signup {
        public String name;
        public String email;
        public String password;
        public String confirmation;
        public String code;
    }

    public static class Reset {
        public String email;
        public String password;
        public String confirmation;
        public String code;
    }

    public static class Login {
        public String email;
        public String password;
    }

    public static class Profile {
        public String name;
        public Long avatarId;
        /** Removes the avatar; takes precedence over avatarId. */
        public Boolean clearAvatar;
    }

    public static class PasswordChange {
        public String currentPassword;
        public String newPassword;
        public String confirmation;
    }

    public static class AccountView {
        public Long id;
        public String name;
        public String email;
        public Long avatarId;
        public String registeredAt;
        public long created;
        public long joined;
        public long completed;
    }

    public static class SessionView {
        public String csrf;
        public AccountView account;
        public boolean admin;
    }

    @Inject
    private AccountService service;

    @Inject
    private AccessGuard guard;

    @Inject
    private TripService trips;

    @Inject
    private MediaService media;

    @Context
    private HttpServletRequest request;

    private final SecureRandom random = new SecureRandom();

    @GET
    @Path("session")
    @PublicEndpoint
    public Response bootstrap() {
        HttpSession session = request.getSession(false);
        AccountEntity account = null;
        if (session != null) {
            Object id = session.getAttribute(SessionKeys.ACCOUNT_ID);
            if (id instanceof Long accountId) {
                account = service.find(accountId);
                if (account == null || account.disabled) {
                    session.invalidate();
                    session = null;
                    account = null;
                }
            }
        }
        if (session == null) {
            session = request.getSession(true);
        }
        String csrf = (String) session.getAttribute(SessionKeys.CSRF);
        if (csrf == null) {
            csrf = newToken();
            session.setAttribute(SessionKeys.CSRF, csrf);
        }
        SessionView view = new SessionView();
        view.csrf = csrf;
        view.admin = account != null && account.admin;
        view.account = account == null ? null : view(account);
        return Response.ok(view).build();
    }

    @POST
    @Path("session")
    @PublicEndpoint
    public Response signIn(Login body) {
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide email and password.", null);
        }
        AccountEntity account = service.authenticate(body.email, body.password);

        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(SessionKeys.ACCOUNT_ID, account.id);
        session.setAttribute(SessionKeys.ADMIN, account.admin);
        String csrf = newToken();
        session.setAttribute(SessionKeys.CSRF, csrf);
        // The session mechanism restores the caller from the session on the next request.

        SessionView view = new SessionView();
        view.csrf = csrf;
        view.admin = account.admin;
        view.account = view(account);
        return Response.ok(view).build();
    }

    @DELETE
    @Path("session")
    public Response signOut() {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return Response.noContent().build();
    }

    @POST
    @Path("codes")
    @PublicEndpoint
    public Response issueCode(Code body) {
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide email and purpose.", null);
        }
        service.issueCode(body.email, body.purpose);
        return Response.noContent().build();
    }

    @POST
    @Path("accounts")
    @PublicEndpoint
    public Response register(Signup body) {
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the registration fields.", null);
        }
        AccountEntity account = service.register(body.name, body.email, body.password, body.confirmation, body.code);
        return Response.status(201).entity(view(account)).build();
    }

    @POST
    @Path("resets")
    @PublicEndpoint
    public Response resetPassword(Reset body) {
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the reset fields.", null);
        }
        service.resetPassword(body.email, body.password, body.confirmation, body.code);
        return Response.noContent().build();
    }

    @GET
    @Path("me")
    public Response profile() {
        return Response.ok(view(guard.requireAccount())).build();
    }

    @PUT
    @Path("me")
    public Response updateProfile(Profile body) {
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the profile fields.", null);
        }
        AccountEntity account = guard.requireAccount();
        boolean clearAvatar = Boolean.TRUE.equals(body.clearAvatar);
        media.requireOwned(account.id, clearAvatar ? null : body.avatarId);
        return Response.ok(view(service.updateProfile(account.id, body.name, body.avatarId, clearAvatar))).build();
    }

    @PUT
    @Path("me/password")
    public Response changePassword(PasswordChange body) {
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the password fields.", null);
        }
        AccountEntity account = guard.requireAccount();
        service.changePassword(account.id, body.currentPassword, body.newPassword, body.confirmation);
        return Response.noContent().build();
    }

    private AccountView view(AccountEntity account) {
        TripService.Stats stats = trips.statistics(account.id);
        AccountView view = new AccountView();
        view.id = account.id;
        view.name = account.displayName;
        view.email = account.email;
        view.avatarId = account.avatar;
        view.registeredAt = Times.iso(account.registeredAt);
        view.created = stats.created();
        view.joined = stats.joined();
        view.completed = stats.completed();
        return view;
    }

    private String newToken() {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
