package edu.cst3492.tripsync.itinerary;

import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.TripEntity;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the itinerary views of the contract. The offset of an endpoint is derived from the stored
 * instant, so an ambiguous local time is returned exactly as it was resolved.
 */
public final class ItineraryViews {

    private ItineraryViews() {
    }

    public static Views.Item item(OccurrenceEntity entity) {
        Views.Item view = new Views.Item();
        view.id = entity.id;
        view.version = entity.rev;
        view.slot = slot(entity);
        return view;
    }

    public static Views.Slot slot(OccurrenceEntity entity) {
        Views.Slot slot = new Views.Slot();
        slot.proposalId = entity.proposalId;
        slot.start = point(entity.fromCity, entity.fromPlace, entity.startLocal, entity.startZone,
                entity.startUtc);
        slot.end = point(entity.toCity, entity.toPlace, entity.endLocal, entity.endZone, entity.endUtc);
        slot.notes = entity.notes;
        return slot;
    }

    public static Views.Itinerary itinerary(TripEntity trip, List<OccurrenceEntity> items) {
        Views.Itinerary view = new Views.Itinerary();
        view.planVersion = trip.planRev;
        view.days = new ArrayList<>();
        if (trip.hasDates()) {
            long span = ChronoUnit.DAYS.between(trip.startDay, trip.endDay);
            for (long day = 0; day <= span; day++) {
                view.days.add(trip.startDay.plusDays(day).toString());
            }
        }
        view.items = new ArrayList<>();
        for (OccurrenceEntity item : items) {
            view.items.add(item(item));
        }
        return view;
    }

    public static Views.History history(TripChangeEntity change, String actorName) {
        Views.History view = new Views.History();
        view.actor = actorName;
        view.action = change.action;
        view.at = Times.iso(change.happenedAt);
        view.source = change.source;
        view.objectId = objectId(change.target);
        view.changes = new ArrayList<>();
        if (change.beforeJson != null) {
            view.changes.add("before " + change.beforeJson);
        }
        if (change.afterJson != null) {
            view.changes.add("after " + change.afterJson);
        }
        return view;
    }

    private static Views.Point point(Long cityId, String place, LocalDateTime local, String zone,
                                     LocalDateTime utc) {
        Views.Point point = new Views.Point();
        point.cityId = cityId;
        point.place = place;
        point.local = Times.localMinutes(local);
        point.zone = zone;
        point.offset = offset(zone, utc);
        return point;
    }

    private static String offset(String zone, LocalDateTime utc) {
        if (zone == null || utc == null) {
            return null;
        }
        try {
            return ZoneId.of(zone).getRules().getOffset(utc.toInstant(ZoneOffset.UTC)).getId();
        } catch (Exception failure) {
            return null;
        }
    }

    private static Long objectId(String target) {
        if (target == null) {
            return null;
        }
        int colon = target.lastIndexOf(':');
        if (colon < 0 || colon + 1 >= target.length()) {
            return null;
        }
        try {
            return Long.valueOf(target.substring(colon + 1));
        } catch (NumberFormatException failure) {
            return null;
        }
    }
}
