package edu.cst3492.tripsync.availability;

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
import java.time.LocalDate;

/**
 * M04 endpoints: replies, matches and the organiser's date decision. Field names follow openapi.json.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AvailabilityResource {

    public static class ReplyBody {
        public java.util.List<Views.Answer> days;
    }

    public static class DateDecision {
        public String start;
        public String end;
        public boolean confirm;
        public java.util.List<String> acknowledge;
        public Long revision;
    }

    @Inject
    private AvailabilityService service;

    @Inject
    private TripService trips;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @PUT
    @Path("trips/{trip}/availability/me")
    public Response submitDates(@PathParam("trip") long tripId, ReplyBody body) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the days.", null);
        }
        return Response.ok(service.submit(tripId, accountId, body.days)).build();
    }

    @GET
    @Path("trips/{trip}/availability/me")
    public Response ownDates(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        return Response.ok(service.own(tripId, accountId)).build();
    }

    @GET
    @Path("trips/{trip}/matches")
    public Response matchDates(@PathParam("trip") long tripId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        return Response.ok(service.matches(tripId)).build();
    }

    @POST
    @Path("trips/{trip}/selection")
    public Response chooseDates(@PathParam("trip") long tripId, DateDecision body,
                                @HeaderParam("If-Match") String ifMatch,
                                @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the chosen range.", null);
        }
        String fingerprint = Fingerprints.of(body.start, body.end, String.valueOf(body.confirm));
        TripEntity trip = service.chooseDates(tripId, accountId, parseDate(body.start, "start"),
                parseDate(body.end, "end"), body.confirm, Headers.version(ifMatch),
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.ok(TripViews.of(trip, accountId, trips.destinations(trip.id))).build();
    }

    private LocalDate parseDate(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("INVALID_DATE", "Provide a date as YYYY-MM-DD.", field);
        }
        try {
            return LocalDate.parse(raw);
        } catch (Exception failure) {
            throw ApiException.badRequest("INVALID_DATE", "Provide a date as YYYY-MM-DD.", field);
        }
    }
}
