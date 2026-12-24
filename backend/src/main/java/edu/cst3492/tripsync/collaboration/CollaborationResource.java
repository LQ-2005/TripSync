package edu.cst3492.tripsync.collaboration;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Fingerprints;
import edu.cst3492.tripsync.shared.Headers;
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
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** M10 endpoints: proposal comments and the in-app notification inbox. */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CollaborationResource {

    public static class Text {
        public String text;
    }

    @Inject
    private CommentService comments;

    @Inject
    private NoticeService notices;

    @Inject
    private AccessGuard access;

    @Inject
    private TripLifecycle lifecycle;

    @GET
    @Path("trips/{trip}/proposals/{proposal}/comments")
    public Response list(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId) {
        access.requireAccount();
        lifecycle.refresh(tripId);
        access.requireMember(tripId);
        return Response.ok(comments.list(tripId, proposalId)).build();
    }

    @POST
    @Path("trips/{trip}/proposals/{proposal}/comments")
    public Response add(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId, Text body,
                        @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the comment text.", null);
        }
        String fingerprint = Fingerprints.of(body.text);
        CollaborationViews.Comment created = comments.add(tripId, accountId, proposalId, body.text,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.status(201).entity(created).build();
    }

    @DELETE
    @Path("trips/{trip}/proposals/{proposal}/comments/{comment}")
    public Response remove(@PathParam("trip") long tripId, @PathParam("proposal") long proposalId,
                           @PathParam("comment") long commentId) {
        long accountId = access.requireAccount().id;
        access.requireMember(tripId);
        comments.remove(tripId, accountId, proposalId, commentId);
        return Response.noContent().build();
    }

    @GET
    @Path("notifications")
    public Response inbox() {
        long accountId = access.requireAccount().id;
        return Response.ok(notices.inbox(accountId)).build();
    }

    @PUT
    @Path("notifications/read")
    public Response readAll() {
        notices.markAllRead(access.requireAccount().id);
        return Response.noContent().build();
    }

    @PUT
    @Path("notifications/{notice}/read")
    public Response readOne(@PathParam("notice") long noticeId) {
        notices.markRead(access.requireAccount().id, noticeId);
        return Response.noContent().build();
    }
}
