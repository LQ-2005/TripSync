package edu.cst3492.tripsync.admin;

import java.util.List;

/** Response shapes of the admin endpoints (openapi.json Metrics, AdminUser, AdminTrip, Audit, Bucket). */
public final class AdminViews {

    private AdminViews() {
    }

    public static class Bucket {
        public String label;
        public long count;
    }

    public static class Audit {
        public String actor;
        public String at;
        public String target;
        public String action;
        public String reason;
    }

    public static class Metrics {
        public long users;
        public long trips;
        public long active;
        public List<Bucket> registrations;
        public List<Bucket> states;
        public List<Bucket> cities;
        public List<Audit> recent;
    }

    public static class AdminUser {
        public Long id;
        public String name;
        public boolean disabled;
    }

    public static class AdminTrip {
        public Long id;
        public String title;
        public String state;
        public boolean suspended;
    }
}
