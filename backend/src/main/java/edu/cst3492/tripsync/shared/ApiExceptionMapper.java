package edu.cst3492.tripsync.shared;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Renders application failures as the documented Error body. Rejections never carry other users' data.
 */
@Provider
public class ApiExceptionMapper implements ExceptionMapper<ApiException> {

    @Override
    public Response toResponse(ApiException failure) {
        ErrorBody body = new ErrorBody(failure.code(), failure.getMessage(),
                failure.field(), failure.current(), failure.warnings());
        return Response.status(failure.status())
                .type(MediaType.APPLICATION_JSON)
                .entity(body)
                .build();
    }
}
