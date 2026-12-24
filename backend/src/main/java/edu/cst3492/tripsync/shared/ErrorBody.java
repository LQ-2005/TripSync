package edu.cst3492.tripsync.shared;

import java.util.List;

/**
 * Error response body. Field names and optionality follow the Error schema in openapi.json.
 */
public class ErrorBody {

    public String code;
    public String message;
    public String field;
    public Long current;
    public List<String> warnings;

    public ErrorBody() {
    }

    public ErrorBody(String code, String message, String field, Long current, List<String> warnings) {
        this.code = code;
        this.message = message;
        this.field = field;
        this.current = current;
        this.warnings = warnings == null || warnings.isEmpty() ? null : warnings;
    }
}
