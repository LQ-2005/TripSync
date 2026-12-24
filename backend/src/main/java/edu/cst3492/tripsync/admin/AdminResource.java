package edu.cst3492.tripsync.admin;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.shared.ApiException;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** M12 endpoints. Every operation checks the administrator role on the server. */
@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminResource {

    public static class Restriction {
        public Boolean restricted;
        public String reason;
    }

    @Inject
    private AdminService service;

    @GET
    @Path("admin/metrics")
    public Response metrics() {
        service.requireAdmin();
        return Response.ok(service.metrics()).build();
    }

    @GET
    @Path("admin/users")
    public Response users(@QueryParam("q") String query) {
        service.requireAdmin();
        return Response.ok(service.users(query)).build();
    }

    @GET
    @Path("admin/trips")
    public Response trips(@QueryParam("q") String query) {
        service.requireAdmin();
        return Response.ok(service.trips(query)).build();
    }

    @PUT
    @Path("admin/users/{user}/restriction")
    public Response restrictUser(@PathParam("user") long userId, Restriction body) {
        AccountEntity admin = service.requireAdmin();
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide restricted and reason.", null);
        }
        return Response.ok(service.restrictUser(admin.id, userId, body.restricted, body.reason)).build();
    }

    @PUT
    @Path("admin/trips/{trip}/restriction")
    public Response restrictTrip(@PathParam("trip") long tripId, Restriction body) {
        AccountEntity admin = service.requireAdmin();
        if (body == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide restricted and reason.", null);
        }
        return Response.ok(service.restrictTrip(admin.id, tripId, body.restricted, body.reason)).build();
    }

    @GET
    @Path("admin/logs")
    public Response logs() {
        service.requireAdmin();
        return Response.ok(service.logs()).build();
    }
}
