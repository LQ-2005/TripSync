package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.geography.GeographyViews;
import edu.cst3492.tripsync.shared.Views;
import java.util.List;

/** Request and response shapes of the planning endpoints (openapi.json Message, Chat, Plan, Job, ...). */
public final class PlanningViews {

    private PlanningViews() {
    }

    public static class Message {
        public String role;
        public String content;
        public List<GeographyViews.Place> places;
        public String at;
    }

    public static class Chat {
        public String text;
        public String day;
        public Long itemId;
    }

    public static class Plan {
        public String mode;
        public String source;
        public String instruction;
        public String day;
        public List<Long> itemIds;
        public List<Long> preserve;
        public Boolean allowNew;
        public String pace;
        public String hours;
        public Integer maxPerDay;
        public List<String> breaks;
        public Long parentId;
    }

    public static class Job {
        public Long id;
        public String state;
        public String step;
        public Long candidateId;
        public String error;
        public Plan request;
    }

    public static class Change {
        public String kind;
        public Long itemId;
        public Long proposalId;
        public Views.ProposalInput newActivity;
        public Views.Point start;
        public Views.Point end;
        public String reason;
    }

    public static class Candidate {
        public Long id;
        public String state;
        public String source;
        public long planVersion;
        public List<Change> changes;
        public List<Views.Warning> warnings;
        public List<String> omitted;
        public String impact;
    }

    public static class Snapshot {
        public Long id;
        public Views.Member author;
        public Candidate candidate;
    }

    public static class Apply {
        public Boolean confirm;
        public List<String> acknowledge;
        public Long planVersion;
    }

    /** Stored payload: changes, warnings and omitted items only; prompts never enter a snapshot. */
    public static class Draft {
        public List<Change> changes;
        public List<Views.Warning> warnings;
        public List<String> omitted;
    }
}
