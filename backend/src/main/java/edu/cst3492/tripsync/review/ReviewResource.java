package edu.cst3492.tripsync.review;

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
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;

/**
 * M09 endpoints: the consolidated review, member feedback, publication and reopening. Only the
 * organiser may publish or reopen, and both operations run their checks in one transaction.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ReviewResource {

    public static class Feedback {
        public String decision;
        public String reason;
        public Long planVersion;
    }

    public static class Publish {
        public Long planVersion;
        public Long reviewVersion;
        public List<String> acknowledge;
        public boolean confirm;
    }

    public static class Confirm {
        public boolean confirm;
    }

    @Inject
    private PublicationService service;

    @Inject
    private TripService trips;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @GET
    @Path("trips/{trip}/review")
    public Response review(@PathParam("trip") long tripId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        Views.Review view = service.review(tripId);
        return Response.ok(view).header("ETag", Headers.etag(view.reviewVersion)).build();
    }

    @PUT
    @Path("trips/{trip}/feedback/me")
    public Response feedback(@PathParam("trip") long tripId, Feedback body) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        if (body == null || body.planVersion == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the decision and the plan version.", null);
        }
        Views.Review view = service.feedback(tripId, accountId, parseDecision(body.decision), body.reason,
                body.planVersion);
        return Response.ok(view).build();
    }

    @POST
    @Path("trips/{trip}/publish")
    public Response publish(@PathParam("trip") long tripId, Publish body,
                            @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        if (body == null || body.planVersion == null || body.reviewVersion == null) {
            throw ApiException.badRequest("INVALID_BODY",
                    "Provide the plan version, the review version and the acknowledgement.", null);
        }
        String fingerprint = Fingerprints.of(String.valueOf(body.planVersion),
                String.valueOf(body.reviewVersion), String.valueOf(body.confirm),
                body.acknowledge == null ? "" : String.join(",", body.acknowledge));
        TripEntity trip = service.publish(tripId, accountId, body.planVersion, body.reviewVersion,
                body.acknowledge, body.confirm, Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.ok(TripViews.of(trip, accountId, trips.destinations(trip.id))).build();
    }

    @POST
    @Path("trips/{trip}/reopen")
    public Response reopen(@PathParam("trip") long tripId, Confirm body,
                           @HeaderParam("If-Match") String ifMatch,
                           @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        boolean confirm = body != null && body.confirm;
        String fingerprint = Fingerprints.of(String.valueOf(confirm));
        TripEntity trip = service.reopen(tripId, accountId, Headers.version(ifMatch), confirm,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.ok(TripViews.of(trip, accountId, trips.destinations(trip.id))).build();
    }

    private FeedbackDecision parseDecision(String raw) {
        if (raw == null) {
            throw ApiException.badRequest("INVALID_DECISION",
                    "Provide CONFIRMED, CHANGES or PENDING.", "decision");
        }
        try {
            return FeedbackDecision.valueOf(raw);
        } catch (IllegalArgumentException failure) {
            throw ApiException.badRequest("INVALID_DECISION",
                    "Provide CONFIRMED, CHANGES or PENDING.", "decision");
        }
    }
}
