package edu.cst3492.tripsync.proposal;

import edu.cst3492.tripsync.shared.Hours;
import edu.cst3492.tripsync.shared.Views;

/**
 * Builds the Proposal view of the contract. The activity part mirrors ProposalInput, so a client can
 * send the same object back when editing.
 */
public final class ProposalViews {

    private ProposalViews() {
    }

    public static Views.Proposal of(ProposalEntity entity) {
        Views.Proposal view = new Views.Proposal();
        view.id = entity.id;
        view.authorId = entity.author;
        view.version = entity.rev;
        view.source = entity.origin;

        Views.ProposalInput activity = new Views.ProposalInput();
        activity.name = entity.name;
        activity.category = entity.category == null ? null : entity.category.name();
        activity.cityId = entity.cityId;
        activity.location = entity.location;
        activity.durationMinutes = entity.durationMin;
        activity.placeId = entity.providerId;
        activity.coverId = entity.cover;
        activity.description = entity.description;
        activity.link = entity.link;
        activity.period = entity.period == null ? null : entity.period.name();
        activity.latitude = entity.latitude == null ? null : entity.latitude.doubleValue();
        activity.longitude = entity.longitude == null ? null : entity.longitude.doubleValue();
        java.util.List<String> hours = Hours.decode(entity.openingHours);
        activity.hours = hours.isEmpty() ? null : hours;
        view.activity = activity;
        return view;
    }
}
