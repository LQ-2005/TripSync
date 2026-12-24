package edu.cst3492.tripsync.shared;

import java.util.List;

/**
 * Application failure that maps directly onto the documented Error contract.
 * Status codes follow docs/design/api.md: 400, 401, 403, 404, 409, 412, 422, 429, 503.
 */
public class ApiException extends RuntimeException {

    private final int status;
    private final String code;
    private final String field;
    private final Long current;
    private final List<String> warnings;

    public ApiException(int status, String code, String message, String field, Long current, List<String> warnings) {
        super(message);
        this.status = status;
        this.code = code;
        this.field = field;
        this.current = current;
        this.warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    public String field() {
        return field;
    }

    public Long current() {
        return current;
    }

    public List<String> warnings() {
        return warnings;
    }

    public static ApiException badRequest(String code, String message, String field) {
        return new ApiException(400, code, message, field, null, null);
    }

    public static ApiException unauthorized(String code, String message) {
        return new ApiException(401, code, message, null, null, null);
    }

    public static ApiException forbidden(String code, String message) {
        return new ApiException(403, code, message, null, null, null);
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(404, code, message, null, null, null);
    }

    public static ApiException conflict(String code, String message, Long current, List<String> warnings) {
        return new ApiException(409, code, message, null, current, warnings);
    }

    public static ApiException preconditionFailed(String code, String message, Long current) {
        return new ApiException(412, code, message, null, current, null);
    }

    public static ApiException unprocessable(String code, String message, String field) {
        return new ApiException(422, code, message, field, null, null);
    }

    public static ApiException tooManyRequests(String code, String message) {
        return new ApiException(429, code, message, null, null, null);
    }

    public static ApiException unavailable(String code, String message) {
        return new ApiException(503, code, message, null, null, null);
    }
}
