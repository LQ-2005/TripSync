package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Fingerprints;
import edu.cst3492.tripsync.shared.Headers;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** M08 endpoints: private thread, background jobs, candidates, shared snapshots and application. */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PlanningResource {

    @Inject
    private PlanningService service;

    @Inject
    private AgentChatService chat;

    @Inject
    private JobRunner runner;

    @Inject
    private AccessGuard access;

    @GET
    @Path("trips/{trip}/thread")
    public Response thread(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.thread(tripId, accountId)).build();
    }

    @POST
    @Path("trips/{trip}/thread")
    public Response ask(@PathParam("trip") long tripId, PlanningViews.Chat body) {
        long accountId = access.requireAccount().id;
        return Response.ok(chat.ask(tripId, accountId, body)).build();
    }

    @DELETE
    @Path("trips/{trip}/thread")
    public Response clearThread(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        service.clearThread(tripId, accountId);
        return Response.noContent().build();
    }

    @POST
    @Path("trips/{trip}/jobs")
    public Response generate(@PathParam("trip") long tripId, PlanningViews.Plan body,
                             @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the planning request.", null);
        }
        String fingerprint = Fingerprints.of(PlanCodec.planToJson(body));
        PlanningViews.Job job = service.submitJob(tripId, accountId, body,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        if (PlanningJobEntity.PENDING.equals(job.state)) {
            runner.submit(job.id, tripId, accountId);
        }
        return Response.status(202).entity(job).build();
    }

    @GET
    @Path("trips/{trip}/jobs")
    public Response jobs(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.jobs(tripId, accountId)).build();
    }

    @GET
    @Path("trips/{trip}/jobs/{job}")
    public Response job(@PathParam("trip") long tripId, @PathParam("job") long jobId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.job(tripId, accountId, jobId)).build();
    }

    @DELETE
    @Path("trips/{trip}/jobs/{job}")
    public Response cancelJob(@PathParam("trip") long tripId, @PathParam("job") long jobId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.cancelJob(tripId, accountId, jobId)).build();
    }

    @GET
    @Path("trips/{trip}/candidates")
    public Response candidates(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.candidates(tripId, accountId)).build();
    }

    @GET
    @Path("trips/{trip}/candidates/{candidate}")
    public Response candidate(@PathParam("trip") long tripId, @PathParam("candidate") long candidateId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.candidate(tripId, accountId, candidateId)).build();
    }

    @DELETE
    @Path("trips/{trip}/candidates/{candidate}")
    public Response discard(@PathParam("trip") long tripId, @PathParam("candidate") long candidateId) {
        long accountId = access.requireAccount().id;
        service.discardCandidate(tripId, accountId, candidateId);
        return Response.noContent().build();
    }

    @POST
    @Path("trips/{trip}/candidates/{candidate}/share")
    public Response share(@PathParam("trip") long tripId, @PathParam("candidate") long candidateId,
                          @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        String fingerprint = Fingerprints.of("share", String.valueOf(candidateId));
        PlanningViews.Snapshot snapshot = service.shareCandidate(tripId, accountId, candidateId,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.status(201).entity(snapshot).build();
    }

    @POST
    @Path("trips/{trip}/candidates/{candidate}/apply")
    public Response apply(@PathParam("trip") long tripId, @PathParam("candidate") long candidateId,
                          PlanningViews.Apply body, @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        String fingerprint = Fingerprints.of("apply", String.valueOf(candidateId),
                body == null ? null : String.valueOf(body.confirm),
                body == null || body.planVersion == null ? null : body.planVersion.toString(),
                body == null || body.acknowledge == null ? null : String.join(",", body.acknowledge));
        return Response.ok(service.applyCandidate(tripId, accountId, candidateId, body,
                Headers.required(key, "Idempotency-Key"), fingerprint)).build();
    }

    @GET
    @Path("trips/{trip}/shares")
    public Response shares(@PathParam("trip") long tripId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.shares(tripId, accountId)).build();
    }

    @GET
    @Path("trips/{trip}/shares/{share}")
    public Response shareView(@PathParam("trip") long tripId, @PathParam("share") long shareId) {
        long accountId = access.requireAccount().id;
        return Response.ok(service.share(tripId, accountId, shareId)).build();
    }

    @DELETE
    @Path("trips/{trip}/shares/{share}")
    public Response revoke(@PathParam("trip") long tripId, @PathParam("share") long shareId) {
        long accountId = access.requireAccount().id;
        service.revokeShare(tripId, accountId, shareId);
        return Response.noContent().build();
    }

    @POST
    @Path("trips/{trip}/shares/{share}/copy")
    public Response copy(@PathParam("trip") long tripId, @PathParam("share") long shareId,
                         @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        String fingerprint = Fingerprints.of("copy", String.valueOf(shareId));
        PlanningViews.Candidate candidate = service.copyShare(tripId, accountId, shareId,
                Headers.required(key, "Idempotency-Key"), fingerprint);
        return Response.status(201).entity(candidate).build();
    }

    @POST
    @Path("trips/{trip}/shares/{share}/apply")
    public Response applyShare(@PathParam("trip") long tripId, @PathParam("share") long shareId,
                               PlanningViews.Apply body, @HeaderParam("Idempotency-Key") String key) {
        long accountId = access.requireAccount().id;
        String fingerprint = Fingerprints.of("applyShare", String.valueOf(shareId),
                body == null ? null : String.valueOf(body.confirm),
                body == null || body.planVersion == null ? null : body.planVersion.toString(),
                body == null || body.acknowledge == null ? null : String.join(",", body.acknowledge));
        return Response.ok(service.applyShare(tripId, accountId, shareId, body,
                Headers.required(key, "Idempotency-Key"), fingerprint)).build();
    }
}
