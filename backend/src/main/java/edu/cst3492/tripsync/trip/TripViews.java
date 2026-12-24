package edu.cst3492.tripsync.trip;

import edu.cst3492.tripsync.shared.Views;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the Trip view of the contract from the entity and its active destinations.
 */
public final class TripViews {

    private TripViews() {
    }

    public static Views.Trip of(TripEntity trip, long accountId, List<DestinationEntity> destinations) {
        Views.Trip view = new Views.Trip();
        view.id = trip.id;
        view.title = trip.title;
        view.description = trip.description;
        view.coverId = trip.cover;
        view.role = trip.organiser != null && trip.organiser.equals(accountId) ? "ORGANISER" : "MEMBER";
        view.zone = trip.zone;
        view.state = trip.state.name();
        view.expired = trip.expired;
        view.suspended = trip.suspended;
        view.mode = trip.mode.name();
        view.start = String.valueOf(trip.hasDates() ? trip.startDay : trip.windowStart);
        view.end = String.valueOf(trip.hasDates() ? trip.endDay : trip.windowEnd);
        view.days = trip.days;
        view.version = trip.rev;

        List<Views.City> cities = new ArrayList<>();
        for (DestinationEntity destination : destinations) {
            if (destination.retiredAt != null) {
                continue;
            }
            Views.City city = new Views.City();
            city.id = destination.id;
            city.name = destination.name;
            city.zone = destination.zone;
            cities.add(city);
        }
        view.cities = cities;
        return view;
    }
}
