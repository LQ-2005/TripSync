package edu.cst3492.tripsync.shared;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Last line of defence. Container failures keep their status; anything unexpected becomes a 500
 * without leaking internals.
 */
@Provider
public class UncaughtExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(UncaughtExceptionMapper.class.getName());

    @Override
    public Response toResponse(Throwable failure) {
        if (failure instanceof ApiException api) {
            return new ApiExceptionMapper().toResponse(api);
        }
        if (failure instanceof WebApplicationException web) {
            LOG.log(Level.WARNING, "Container rejection while serving a request", web);
            int status = web.getResponse().getStatus();
            String code = switch (status) {
                case 400 -> "BAD_REQUEST";
                case 401 -> "UNAUTHENTICATED";
                case 403 -> "FORBIDDEN";
                case 404 -> "NOT_FOUND";
                case 405 -> "METHOD_NOT_ALLOWED";
                case 406 -> "NOT_ACCEPTABLE";
                case 415 -> "UNSUPPORTED_MEDIA_TYPE";
                default -> "REQUEST_FAILED";
            };
            return Response.status(status)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(new ErrorBody(code, "The request could not be processed.", null, null, null))
                    .build();
        }
        LOG.log(Level.SEVERE, "Unhandled failure while serving a request", failure);
        return Response.status(500)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErrorBody("INTERNAL", "The request could not be completed.", null, null, null))
                .build();
    }
}
