package edu.cst3492.tripsync.shared;

import java.util.List;

/**
 * Data carriers shared by several resources. Field names and optionality follow openapi.json;
 * public fields keep the JSON mapping explicit.
 */
public final class Views {

    private Views() {
    }

    public static class City {
        public Long id;
        public String name;
        public String zone;
    }

    public static class Member {
        public Long id;
        public String name;
        public String role;
        public boolean blocked;
    }

    public static class Warning {
        public String id;
        public String level;
        public String message;
        public List<Long> itemIds;
    }

    public static class Point {
        public Long cityId;
        public String place;
        public String local;
        public String zone;
        public String offset;
    }

    public static class Slot {
        public Long proposalId;
        public Point start;
        public Point end;
        public String notes;
        public List<String> acknowledge;
    }

    public static class Item {
        public Long id;
        public Slot slot;
        public long version;
    }

    public static class Trip {
        public Long id;
        public String title;
        public List<City> cities;
        public String role;
        public String zone;
        public String state;
        public boolean expired;
        public boolean suspended;
        public String mode;
        public String start;
        public String end;
        public int days;
        public long version;
        public String description;
        public Long coverId;
    }

    public static class Revisions {
        public long trip;
        public long plan;
        public long roster;
        public long votes;
        public long review;
        public long proposals;
        public long availability;
        public long comments;
    }

    public static class Impact {
        public List<Long> moved;
        public List<Long> unscheduled;
        public List<String> warnings;
        public long revision;
    }

    public static class Answer {
        public String day;
        public String status;
    }

    public static class Reply {
        public List<Answer> days;
    }

    public static class Window {
        public String start;
        public String end;
        public int available;
        public int maybe;
        public int unavailable;
        public double score;
        public String grade;
        public List<String> reasons;
        public List<String> coordinationDays;
    }

    public static class Matches {
        public List<Window> windows;
        public List<Member> pending;
        public boolean provisional;
        public Integer shorterDays;
        public Window shorterWindow;
        public boolean expand;
        public long revision;
    }

    public static class Ballot {
        public Member member;
        public String choice;
    }

    public static class Votes {
        public List<Ballot> ballots;
        public List<Member> missing;
        public double turnout;
        public Double score;
        public String grade;
    }

    public static class Proposal {
        public Long id;
        public Long authorId;
        public ProposalInput activity;
        public long version;
        public String source;
    }

    public static class ProposalInput {
        public String name;
        public String category;
        public Long cityId;
        public String location;
        public Integer durationMinutes;
        public String placeId;
        public Long coverId;
        public String description;
        public String link;
        public String period;
        /** Confirms that a core change resets the votes of the proposal. */
        public Boolean confirmReset;
        /** Allows a proposal that looks like an existing one. */
        public boolean allowDuplicate;
        /** Coordinates returned by the place service; absent for manual entries. */
        public Double latitude;
        public Double longitude;
        /** Weekday opening hours reported by the place service; absent when unknown. */
        public List<String> hours;
    }

    public static class Feedback {
        public String decision;
        public String reason;
        public long planVersion;
    }

    public static class Opinion {
        public Member member;
        public Feedback feedback;
    }

    public static class Review {
        public long planVersion;
        public long reviewVersion;
        public List<Opinion> feedback;
        public List<Member> pending;
        public List<Warning> warnings;
    }

    public static class Itinerary {
        public long planVersion;
        public List<String> days;
        public List<Item> items;
    }

    public static class Check {
        public List<Warning> warnings;
        public long planVersion;
    }

    public static class History {
        public String actor;
        public String action;
        public String at;
        public String source;
        public Long objectId;
        public List<String> changes;
    }

    public static Warning warning(edu.cst3492.tripsync.itinerary.ScheduleValidator.Warning source) {
        Warning view = new Warning();
        view.id = source.id();
        view.level = source.level();
        view.message = source.message();
        view.itemIds = source.itemIds();
        return view;
    }
}
