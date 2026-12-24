package edu.cst3492.tripsync.shared;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * REST entry point. Combined with the /api context root this exposes /api/v1 as documented.
 */
@ApplicationPath("/v1")
public class ApiApplication extends Application {
}
