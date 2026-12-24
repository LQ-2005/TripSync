package edu.cst3492.tripsync.planning;

/** Failure of a planning job with a stable code stored on the job row. */
public class AgentException extends RuntimeException {

    private final String code;

    public AgentException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
