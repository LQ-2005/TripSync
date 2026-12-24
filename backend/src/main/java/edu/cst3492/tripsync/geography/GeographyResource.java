package edu.cst3492.tripsync.geography;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripLifecycle;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** M11 endpoints: place search, transfer estimate and the daily map. */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class GeographyResource {

    public static class Route {
        public Views.Point from;
        public Views.Point to;
    }

    @Inject
    private PlacesService service;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @GET
    @Path("trips/{trip}/places")
    public Response places(@PathParam("trip") long tripId, @QueryParam("q") String query) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        return Response.ok(service.search(query)).build();
    }

    @POST
    @Path("trips/{trip}/routes")
    public Response route(@PathParam("trip") long tripId, Route body) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        if (body == null || body.from == null || body.to == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide both endpoints.", "from");
        }
        access.requireTrip(tripId);
        return Response.ok(service.estimate(tripId, body.from.cityId, body.from.place,
                body.to.cityId, body.to.place)).build();
    }

    @GET
    @Path("trips/{trip}/map")
    public Response map(@PathParam("trip") long tripId, @QueryParam("day") String day) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        TripEntity trip = access.requireTrip(tripId);
        LocalDate chosen = null;
        if (day != null && !day.isBlank()) {
            try {
                chosen = LocalDate.parse(day);
            } catch (DateTimeParseException failure) {
                throw ApiException.badRequest("INVALID_DAY", "Provide a day as yyyy-MM-dd.", "day");
            }
        }
        return Response.ok(service.map(trip, chosen)).build();
    }
}
