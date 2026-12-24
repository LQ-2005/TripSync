package edu.cst3492.tripsync.trip;

import edu.cst3492.tripsync.media.MediaService;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Fingerprints;
import edu.cst3492.tripsync.shared.Headers;
import edu.cst3492.tripsync.shared.Views;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * M02 endpoints: trip list, creation, detail, editing, versions, date shift, cancellation and
 * deletion. Field names follow openapi.json.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TripResource {

    public static class CreateTrip {
        public String title;
        public List<Views.City> cities;
        public String mode;
        public String start;
        public String end;
        public Integer days;
        public String description;
        public Long coverId;
    }

    public static class EditTrip {
        public String title;
        public List<Views.City> cities;
        public String zone;
        public String description;
        public Long coverId;
        public String windowStart;
        public String windowEnd;
        public Integer days;
    }

    public static class Range {
        public String start;
        public String end;
    }

    public static class DateDecision {
        public String start;
        public String end;
        public boolean confirm;
        public List<String> acknowledge;
        public Long revision;
    }

    public static class Confirm {
        public boolean confirm;
    }

    @Inject
    private TripService service;

    @Inject
    private AccessGuard access;

    @Inject
    private MediaService media;

    @Inject
    private TripLifecycle lifecycle;

    @GET
    @Path("trips")
    public Response listTrips() {
        long accountId = access.requireAccount().id;
        List<Views.Trip> views = new ArrayList<>();
        for (TripEntity trip : service.listFor(accountId)) {
            views.add(view(trip, accountId));
        }
        return Response.ok(views).build();
    }

    @POST
    @Path("trips")
    public Response createTrip(CreateTrip body,
                               @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the trip fields.", null);
        }
        if (body.coverId != null) {
            media.requireOwned(accountId, body.coverId);
        }
        TripMode mode = parseMode(body.mode);
        List<TripService.CityInput> cities = new ArrayList<>();
        if (body.cities != null) {
            for (Views.City city : body.cities) {
                cities.add(new TripService.CityInput(city == null ? null : city.name,
                        city == null ? null : city.zone, city == null ? null : city.id));
            }
        }
        TripService.NewTrip input = new TripService.NewTrip(body.title, cities, mode,
                parseDate(body.start, "start"), parseDate(body.end, "end"), body.days, body.description,
                body.coverId);
        String fingerprint = Fingerprints.of(body.title, body.mode, body.start, body.end,
                body.days == null ? null : body.days.toString(), body.description,
                cityFingerprint(body.cities));

        TripEntity trip = service.create(accountId, input, Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.status(201).entity(view(trip, accountId)).build();
    }

    @GET
    @Path("trips/{trip}")
    public Response trip(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        return Response.ok(view(access.requireTrip(tripId), accountId)).build();
    }

    @PATCH
    @Path("trips/{trip}")
    public Response editTrip(@PathParam("trip") long tripId, EditTrip body,
                             @HeaderParam("If-Match") String ifMatch) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the fields to change.", null);
        }
        if (body.coverId != null) {
            media.requireOwned(accountId, body.coverId);
        }
        List<TripService.CityInput> cities = null;
        if (body.cities != null) {
            cities = new ArrayList<>();
            for (Views.City city : body.cities) {
                cities.add(new TripService.CityInput(city == null ? null : city.name,
                        city == null ? null : city.zone, city == null ? null : city.id));
            }
        }
        TripService.EditTrip input = new TripService.EditTrip(body.title, cities, body.zone, body.description,
                parseOptionalDate(body.windowStart, "windowStart"),
                parseOptionalDate(body.windowEnd, "windowEnd"), body.days, body.coverId);
        TripEntity trip = service.edit(tripId, accountId, input, Headers.version(ifMatch));
        return Response.ok(view(trip, accountId)).build();
    }

    @DELETE
    @Path("trips/{trip}")
    public Response deleteTrip(@PathParam("trip") long tripId,
                               @HeaderParam("If-Match") String ifMatch,
                               @QueryParam("confirm") Boolean confirm) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        service.delete(tripId, accountId, Headers.version(ifMatch), Boolean.TRUE.equals(confirm));
        return Response.noContent().build();
    }

    @GET
    @Path("trips/{trip}/versions")
    public Response pollVersions(@PathParam("trip") long tripId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        TripEntity trip = access.requireTrip(tripId);
        Views.Revisions revisions = new Views.Revisions();
        revisions.trip = trip.rev;
        revisions.plan = trip.planRev;
        revisions.roster = trip.rosterRev;
        revisions.votes = trip.ballotRev;
        revisions.review = trip.reviewRev;
        revisions.proposals = trip.proposalRev;
        revisions.availability = trip.availabilityRev;
        revisions.comments = trip.commentRev;
        return Response.ok(revisions).build();
    }

    @POST
    @Path("trips/{trip}/dates/preview")
    public Response previewShift(@PathParam("trip") long tripId, Range body) {
        access.requireAccount();
        access.requireOrganiser(tripId);
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the range.", null);
        }
        return Response.ok(service.previewShift(tripId, parseDate(body.start, "start"),
                parseDate(body.end, "end"))).build();
    }

    @PUT
    @Path("trips/{trip}/dates")
    public Response shiftDates(@PathParam("trip") long tripId, DateDecision body,
                               @HeaderParam("If-Match") String ifMatch,
                               @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the date decision.", null);
        }
        String fingerprint = Fingerprints.of(body.start, body.end, String.valueOf(body.confirm));
        TripEntity trip = service.shiftDates(tripId, accountId, parseDate(body.start, "start"),
                parseDate(body.end, "end"), body.confirm, Headers.version(ifMatch),
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.ok(view(trip, accountId)).build();
    }

    @POST
    @Path("trips/{trip}/cancel")
    public Response cancelTrip(@PathParam("trip") long tripId, Confirm body,
                               @HeaderParam("If-Match") String ifMatch,
                               @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireOrganiser(tripId);
        boolean confirm = body != null && body.confirm;
        String fingerprint = Fingerprints.of(String.valueOf(confirm));
        TripEntity trip = service.cancel(tripId, accountId, Headers.version(ifMatch), confirm,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.ok(view(trip, accountId)).build();
    }

    private Views.Trip view(TripEntity trip, long accountId) {
        return TripViews.of(trip, accountId, service.destinations(trip.id));
    }

    private String cityFingerprint(List<Views.City> cities) {
        if (cities == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (Views.City city : cities) {
            out.append(city == null ? "" : city.name).append('/')
                    .append(city == null ? "" : city.zone).append(';');
        }
        return out.toString();
    }

    private TripMode parseMode(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return TripMode.valueOf(raw);
        } catch (IllegalArgumentException failure) {
            throw ApiException.badRequest("INVALID_MODE", "Provide FIXED or FLEXIBLE.", "mode");
        }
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

    private LocalDate parseOptionalDate(String raw, String field) {
        return raw == null || raw.isBlank() ? null : parseDate(raw, field);
    }
}
