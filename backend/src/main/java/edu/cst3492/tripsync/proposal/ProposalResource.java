package edu.cst3492.tripsync.proposal;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Fingerprints;
import edu.cst3492.tripsync.shared.Headers;
import edu.cst3492.tripsync.shared.Views;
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
import java.util.ArrayList;
import java.util.List;

/**
 * M05 endpoints. Field names follow openapi.json; editing and deleting require the author or the
 * organiser and the quoted proposal revision.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ProposalResource {

    @Inject
    private ProposalService service;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @GET
    @Path("trips/{trip}/proposals")
    public Response proposals(@PathParam("trip") long tripId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        List<Views.Proposal> views = new ArrayList<>();
        for (ProposalEntity entity : service.list(tripId)) {
            views.add(ProposalViews.of(entity));
        }
        return Response.ok(views).build();
    }

    @POST
    @Path("trips/{trip}/proposals")
    public Response createProposal(@PathParam("trip") long tripId, Views.ProposalInput body,
                                   @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        String fingerprint = Fingerprints.of(
                body == null ? null : body.name,
                body == null ? null : body.category,
                body == null || body.cityId == null ? null : body.cityId.toString(),
                body == null ? null : body.location,
                body == null || body.durationMinutes == null ? null : body.durationMinutes.toString(),
                body == null ? null : body.period,
                body == null ? null : body.description,
                body == null ? null : body.link);
        ProposalEntity entity = service.create(tripId, accountId, body,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.status(201).entity(ProposalViews.of(entity)).build();
    }

    @GET
    @Path("trips/{trip}/proposals/{proposal}")
    public Response proposal(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        ProposalEntity entity = service.require(tripId, proposalId);
        return Response.ok(ProposalViews.of(entity))
                .header("ETag", Headers.etag(entity.rev))
                .build();
    }

    @PUT
    @Path("trips/{trip}/proposals/{proposal}")
    public Response editProposal(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId,
                                 Views.ProposalInput body, @HeaderParam("If-Match") String ifMatch) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the proposal fields.", null);
        }
        ProposalEntity entity = service.edit(tripId, accountId, proposalId, body, Headers.version(ifMatch));
        return Response.ok(ProposalViews.of(entity))
                .header("ETag", Headers.etag(entity.rev))
                .build();
    }

    @DELETE
    @Path("trips/{trip}/proposals/{proposal}")
    public Response deleteProposal(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId,
                                   @HeaderParam("If-Match") String ifMatch,
                                   @QueryParam("confirm") Boolean confirm) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        service.delete(tripId, accountId, proposalId, Headers.version(ifMatch), Boolean.TRUE.equals(confirm));
        return Response.noContent().build();
    }
}
