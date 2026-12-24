package edu.cst3492.tripsync.voting;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.trip.TripLifecycle;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/**
 * M06 endpoints: named ballots of one proposal. Only the voter may change or withdraw their own
 * choice, and every change returns the refreshed score.
 */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class VotingResource {

    public static class Vote {
        public String choice;
    }

    @Inject
    private VotingService service;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @GET
    @Path("trips/{trip}/proposals/{proposal}/votes")
    public Response votes(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        return Response.ok(service.votes(tripId, proposalId)).build();
    }

    @PUT
    @Path("trips/{trip}/proposals/{proposal}/votes/me")
    public Response vote(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId, Vote body) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        return Response.ok(service.vote(tripId, accountId, proposalId, parseChoice(body))).build();
    }

    @DELETE
    @Path("trips/{trip}/proposals/{proposal}/votes/me")
    public Response withdraw(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        return Response.ok(service.withdraw(tripId, accountId, proposalId)).build();
    }

    private VoteChoice parseChoice(Vote body) {
        if (body == null || body.choice == null) {
            throw ApiException.badRequest("INVALID_CHOICE",
                    "Provide INTERESTED, NEUTRAL or AGAINST.", "choice");
        }
        try {
            return VoteChoice.valueOf(body.choice);
        } catch (IllegalArgumentException failure) {
            throw ApiException.badRequest("INVALID_CHOICE",
                    "Provide INTERESTED, NEUTRAL or AGAINST.", "choice");
        }
    }
}
