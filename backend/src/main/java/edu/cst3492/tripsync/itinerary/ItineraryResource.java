package edu.cst3492.tripsync.itinerary;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Fingerprints;
import edu.cst3492.tripsync.shared.Headers;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripLifecycle;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.LocalDateTime;

/**
 * M07 endpoints: the shared itinerary, its items, the read only slot check and the change history.
 *
 * <p>Writes carry the quoted item revision through If-Match and revalidate against the latest
 * committed schedule. The optional {@code item} query parameter of the slot check excludes the item
 * that is being edited, so an edit never compares against itself.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ItineraryResource {

    @Inject
    private ItineraryService service;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @GET
    @Path("trips/{trip}/itinerary")
    public Response schedule(@PathParam("trip") long tripId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        TripEntity trip = access.requireTrip(tripId);
        Views.Itinerary view = ItineraryViews.itinerary(trip, service.items(tripId));
        return Response.ok(view).header("ETag", Headers.etag(trip.planRev)).build();
    }

    @POST
    @Path("trips/{trip}/items")
    public Response addItem(@PathParam("trip") long tripId, Views.Slot body,
                            @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        ItineraryService.SlotInput slot = toSlot(body);
        String fingerprint = Fingerprints.of(
                String.valueOf(slot.proposalId()),
                slot.start().local() == null ? null : slot.start().local().toString(),
                slot.start().zone(), slot.start().offset(),
                slot.end().local() == null ? null : slot.end().local().toString(),
                slot.end().zone(), slot.end().offset(), slot.notes());
        OccurrenceEntity entity = service.add(tripId, accountId, slot,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.status(201).entity(ItineraryViews.item(entity)).build();
    }

    @PUT
    @Path("trips/{trip}/items/{item}")
    public Response editItem(@PathParam("trip") long tripId, @PathParam("item") long itemId,
                             Views.Slot body, @HeaderParam("If-Match") String ifMatch) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        OccurrenceEntity entity = service.edit(tripId, accountId, itemId, toSlot(body),
                Headers.version(ifMatch));
        return Response.ok(ItineraryViews.item(entity)).build();
    }

    @DELETE
    @Path("trips/{trip}/items/{item}")
    public Response removeItem(@PathParam("trip") long tripId, @PathParam("item") long itemId,
                               @HeaderParam("If-Match") String ifMatch) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        service.remove(tripId, accountId, itemId, Headers.version(ifMatch));
        return Response.noContent().build();
    }

    @POST
    @Path("trips/{trip}/validation")
    public Response validateSlot(@PathParam("trip") long tripId, Views.Slot body,
                                 @QueryParam("item") Long editingItemId) {
        access.requireAccount();
        access.requireMember(tripId);
        ItineraryService.CheckResult result = service.validate(tripId, toSlot(body), editingItemId);
        Views.Check view = new Views.Check();
        view.planVersion = result.planVersion();
        view.warnings = new java.util.ArrayList<>();
        for (ScheduleValidator.Warning warning : result.warnings()) {
            view.warnings.add(Views.warning(warning));
        }
        return Response.ok(view).build();
    }

    @GET
    @Path("trips/{trip}/history")
    public Response history(@PathParam("trip") long tripId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        return Response.ok(service.historyViews(tripId)).build();
    }

    private ItineraryService.SlotInput toSlot(Views.Slot body) {
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the slot.", null);
        }
        return new ItineraryService.SlotInput(body.proposalId, toPoint(body.start, "start"),
                toPoint(body.end, "end"), body.notes, body.acknowledge);
    }

    private ItineraryService.PointInput toPoint(Views.Point point, String field) {
        if (point == null) {
            throw ApiException.badRequest("INVALID_SLOT", "Provide both endpoints.", field);
        }
        return new ItineraryService.PointInput(point.cityId, point.place,
                parseLocal(point.local, field + ".local"), point.zone, point.offset);
    }

    private LocalDateTime parseLocal(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("INVALID_TIME", "Provide a local date and time.", field);
        }
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (Exception failure) {
            throw ApiException.badRequest("INVALID_TIME", "Use YYYY-MM-DDTHH:mm.", field);
        }
    }
}
