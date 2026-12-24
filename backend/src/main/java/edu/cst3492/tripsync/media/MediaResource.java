package edu.cst3492.tripsync.media;

import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** Image upload and download for avatars and covers. */
@Path("/")
public class MediaResource {

    public static class Id {
        public Long id;
    }

    @Inject
    private MediaService service;

    @Inject
    private AccessGuard access;

    @POST
    @Path("media")
    @Consumes(MediaType.APPLICATION_OCTET_STREAM)
    @Produces(MediaType.APPLICATION_JSON)
    public Response upload(byte[] body) {
        long accountId = access.requireAccount().id;
        if (body == null) {
            throw ApiException.unprocessable("IMAGE_REQUIRED", "Upload an image file.", "file");
        }
        Id id = new Id();
        id.id = service.store(accountId, body);
        return Response.status(201).entity(id).build();
    }

    @GET
    @Path("media/{asset}")
    @Produces({MediaType.APPLICATION_OCTET_STREAM, "image/png", "image/jpeg", "image/gif", "image/webp"})
    public Response get(@PathParam("asset") long assetId) {
        MediaService.Asset asset = service.load(assetId);
        return Response.ok(asset.bytes()).type(asset.mime()).build();
    }
}
