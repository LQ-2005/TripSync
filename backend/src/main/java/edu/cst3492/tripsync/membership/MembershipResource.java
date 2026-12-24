package edu.cst3492.tripsync.membership;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Fingerprints;
import edu.cst3492.tripsync.shared.Headers;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripLifecycle;
import edu.cst3492.tripsync.trip.TripService;
import edu.cst3492.tripsync.trip.TripViews;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/**
 * M03 endpoints. Field names follow openapi.json; the invitation secret is shown once on rotation.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class MembershipResource {

    public static class Resolve {
        public String token;
    }

    public static class Join {
        public String token;
        public boolean confirm;
        public boolean acceptDates;
    }

    public static class Transfer {
        public Long memberId;
        public boolean confirm;
    }

    public static class DirectInvite {
        public Long accountId;
    }

    @Inject
    private MembershipService service;

    @Inject
    private TripService trips;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @POST
    @Path("trips/{trip}/invitation")
    public Response rotateInvite(@PathParam("trip") long tripId,
                                 @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        String fingerprint = Fingerprints.of(String.valueOf(tripId));
        return Response.ok(service.rotateInvite(tripId, accountId,
                Headers.required(key, "Idempotency-Key"), fingerprint)).build();
    }

    @GET
    @Path("trips/{trip}/invite-suggestions")
    public Response inviteSuggestions(@PathParam("trip") long tripId, @QueryParam("q") String query) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        return Response.ok(service.suggestAccounts(tripId, accountId, query)).build();
    }

    @POST
    @Path("trips/{trip}/invitations/direct")
    public Response inviteDirect(@PathParam("trip") long tripId, DirectInvite body,
                                 @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        if (body == null || body.accountId == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the account to invite.", "accountId");
        }
        String fingerprint = Fingerprints.of(String.valueOf(tripId), String.valueOf(body.accountId));
        Views.Member member = service.inviteDirect(tripId, accountId, body.accountId,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.status(201).entity(member).build();
    }

    @POST
    @Path("invitations/resolve")
    public Response resolveInvite(Resolve body) {
        access.requireAccount();
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the invitation token.", null);
        }
        return Response.ok(service.resolve(body.token)).build();
    }

    @POST
    @Path("invitations/join")
    public Response join(Join body, @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the invitation token.", null);
        }
        String fingerprint = Fingerprints.of(body.token, String.valueOf(body.acceptDates));
        TripEntity trip = service.join(accountId, body.token, body.confirm, body.acceptDates,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.ok(TripViews.of(trip, accountId, trips.destinations(trip.id))).build();
    }

    @GET
    @Path("trips/{trip}/members")
    public Response roster(@PathParam("trip") long tripId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        return Response.ok(service.roster(tripId)).build();
    }

    @DELETE
    @Path("trips/{trip}/members/me")
    public Response leave(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        service.leave(tripId, accountId);
        return Response.noContent().build();
    }

    @DELETE
    @Path("trips/{trip}/members/{member}")
    public Response removeMember(@PathParam("trip") long tripId,
                                 @PathParam("member") long memberId,
                                 @HeaderParam("If-Match") String ifMatch) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        service.removeMember(tripId, accountId, memberId, Headers.version(ifMatch));
        return Response.noContent().build();
    }

    @GET
    @Path("trips/{trip}/restrictions")
    public Response blocked(@PathParam("trip") long tripId) {
        access.requireAccount();
        access.requireOrganiser(tripId);
        return Response.ok(service.blockedMembers(tripId)).build();
    }

    @DELETE
    @Path("trips/{trip}/restrictions/{member}")
    public Response unblock(@PathParam("trip") long tripId, @PathParam("member") long memberId) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        service.unblock(tripId, accountId, memberId);
        return Response.noContent().build();
    }

    @POST
    @Path("trips/{trip}/transfer")
    public Response transfer(@PathParam("trip") long tripId, Transfer body,
                             @HeaderParam("If-Match") String ifMatch,
                             @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        if (body == null || body.memberId == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the target member.", "memberId");
        }
        String fingerprint = Fingerprints.of(String.valueOf(body.memberId), String.valueOf(body.confirm));
        TripEntity trip = service.transfer(tripId, accountId, body.memberId, body.confirm,
                Headers.version(ifMatch), Headers.required(key, "Idempotency-Key"), fingerprint);
        Views.Trip view = TripViews.of(trip, accountId, trips.destinations(trip.id));
        return Response.ok(view).build();
    }
}
