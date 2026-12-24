package edu.cst3492.tripsync.planning;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Read-only snapshot of a trip used by the Java planner, the model tools and draft evaluation. */
public class PlanContext {

    public long tripId;
    public String zone;
    public LocalDate startDay;
    public LocalDate endDay;
    public LocalDate windowStart;
    public LocalDate windowEnd;
    public int days;
    public String state;
    public long planRev;
    public long rosterRev;
    public long ballotRev;
    public String ownerName;
    public List<CityInfo> cities = new ArrayList<>();
    public List<ProposalInfo> proposals = new ArrayList<>();
    public List<ItemInfo> items = new ArrayList<>();

    public static class CityInfo {
        public long id;
        public String name;
        public String zone;
    }

    public static class ProposalInfo {
        public long id;
        public String name;
        public String category;
        public Long cityId;
        public String location;
        public int durationMinutes;
        public String period;
        public BigDecimal latitude;
        public BigDecimal longitude;
        public List<String> hours = new ArrayList<>();
        public String description;
        public String link;
        public Double score;
        public String grade;
        public double turnout;
        public boolean scheduled;
        public String author;
    }

    public static class ItemInfo {
        public long id;
        public long proposalId;
        public String name;
        public String category;
        public LocalDateTime startLocal;
        public LocalDateTime endLocal;
        public LocalDateTime startUtc;
        public LocalDateTime endUtc;
        public String startZone;
        public String endZone;
        public Long fromCity;
        public Long toCity;
        public String fromPlace;
        public String toPlace;
    }

    public ProposalInfo proposal(long id) {
        for (ProposalInfo info : proposals) {
            if (info.id == id) {
                return info;
            }
        }
        return null;
    }

    public CityInfo city(Long id) {
        if (id == null) {
            return null;
        }
        for (CityInfo info : cities) {
            if (info.id == id) {
                return info;
            }
        }
        return null;
    }
}
