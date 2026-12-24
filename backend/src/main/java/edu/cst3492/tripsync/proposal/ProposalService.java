package edu.cst3492.tripsync.proposal;

import edu.cst3492.tripsync.collaboration.NoticeService;
import edu.cst3492.tripsync.media.MediaService;
import edu.cst3492.tripsync.itinerary.OccurrenceEntity;
import edu.cst3492.tripsync.itinerary.TripChangeEntity;
import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Hours;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.JsonText;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.DestinationEntity;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import edu.cst3492.tripsync.voting.BallotEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * M05 proposals: reusable activities with their own votes.
 *
 * <p>A proposal belongs to one trip city and one author. Changing the name, category, city or
 * location is a core change: it needs an explicit confirmation, it requires that no scheduled
 * occurrence is left, and it resets the votes. Cover, description, reference, suggested duration and
 * preferred period keep the votes. Deletion is logical, so history keeps its references.
 */
@ApplicationScoped
public class ProposalService {

    private record Validated(String name, ProposalCategory category, Long cityId, String location,
                             int duration, ProposalPeriod period, String placeId, Long coverId,
                             java.math.BigDecimal latitude, java.math.BigDecimal longitude,
                             java.util.List<String> hours) {
    }

    @PersistenceContext
    private EntityManager em;

    @Inject
    private TripWriteGuard guard;

    @Inject
    private AccessGuard access;

    @Inject
    private Idempotency idempotency;

    @Inject
    private NoticeService notices;

    @Inject
    private MediaService media;

    @Inject
    private Clock clock;

    public List<ProposalEntity> list(long tripId) {
        return em.createQuery("select p from ProposalEntity p where p.tripId = :trip and p.deleted = false "
                        + "order by p.id", ProposalEntity.class)
                .setParameter("trip", tripId)
                .getResultList();
    }

    public ProposalEntity require(long tripId, long proposalId) {
        ProposalEntity proposal = em.find(ProposalEntity.class, proposalId);
        if (proposal == null || proposal.tripId == null || proposal.tripId.longValue() != tripId
                || proposal.deleted) {
            throw ApiException.notFound("PROPOSAL_NOT_FOUND", "The proposal is not part of this trip.");
        }
        return proposal;
    }

    public ProposalEntity create(long tripId, long accountId, Views.ProposalInput input,
                                 String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireOpen(trip);

            String replay = idempotency.replay(accountId, "createProposal", key, fingerprint);
            if (replay != null) {
                return em.find(ProposalEntity.class, Long.parseLong(replay));
            }

            Validated validated = validate(trip, accountId, input);
            if (!input.allowDuplicate) {
                List<String> similar = similar(trip.id, validated.cityId(), validated.name(),
                        validated.location(), null);
                if (!similar.isEmpty()) {
                    throw ApiException.conflict("DUPLICATE_PROPOSAL",
                            "A similar proposal already exists; view it or confirm a duplicate.",
                            null, similar);
                }
            }

            ProposalEntity entity = new ProposalEntity();
            entity.tripId = trip.id;
            entity.author = membership.id;
            entity.cityId = validated.cityId();
            entity.name = validated.name();
            entity.category = validated.category();
            entity.location = validated.location();
            entity.durationMin = validated.duration();
            entity.period = validated.period();
            entity.description = input.description;
            entity.link = input.link;
            entity.providerId = validated.placeId();
            entity.cover = validated.coverId();
            entity.latitude = validated.latitude();
            entity.longitude = validated.longitude();
            entity.openingHours = Hours.encode(validated.hours());
            entity.origin = ProposalEntity.ORIGIN_MANUAL;
            entity.createdAt = Times.now(clock);
            entity.deleted = false;
            entity.rev = 1;
            em.persist(entity);
            em.flush();

            trip.proposalRev++;
            trip.rev++;
            record(trip, accountId, "ADD_PROPOSAL", entity.id, null, describe(entity));
            notices.notifyMembers(trip, accountId, NoticeService.PROPOSAL,
                    "/trips/" + trip.id + "?proposal=" + entity.id);
            idempotency.record(accountId, "createProposal", key, fingerprint, String.valueOf(entity.id));
            return entity;
        });
    }

    public ProposalEntity edit(long tripId, long accountId, long proposalId, Views.ProposalInput input,
                               long expectedRev) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireOpen(trip);
            ProposalEntity entity = require(trip.id, proposalId);
            requireAuthorOrOrganiser(trip, membership, accountId, entity);
            if (entity.rev != expectedRev) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The proposal changed since it was loaded.", entity.rev);
            }

            Validated validated = validate(trip, accountId, input);
            boolean coreChange = !entity.name.equals(validated.name())
                    || entity.category != validated.category()
                    || !Objects.equals(entity.cityId, validated.cityId())
                    || !entity.location.equals(validated.location());

            if (coreChange) {
                List<String> blocking = scheduledReferences(trip.id, entity.id);
                if (!blocking.isEmpty()) {
                    throw ApiException.conflict("PROPOSAL_IN_USE",
                            "Remove every scheduled occurrence before changing the core details.",
                            null, blocking);
                }
                if (!Boolean.TRUE.equals(input.confirmReset)) {
                    throw ApiException.conflict("CONFIRM_RESET_REQUIRED",
                            "Changing the name, category, city or location resets the votes; confirm to continue.",
                            null, null);
                }
            }
            if (!input.allowDuplicate) {
                List<String> similar = similar(trip.id, validated.cityId(), validated.name(),
                        validated.location(), entity.id);
                if (!similar.isEmpty()) {
                    throw ApiException.conflict("DUPLICATE_PROPOSAL",
                            "A similar proposal already exists; view it or confirm a duplicate.",
                            null, similar);
                }
            }

            String before = describe(entity);
            if (coreChange) {
                int removed = em.createQuery("delete from BallotEntity b where b.proposalId = :proposal")
                        .setParameter("proposal", entity.id)
                        .executeUpdate();
                if (removed > 0) {
                    trip.ballotRev++;
                }
            }

            entity.name = validated.name();
            entity.category = validated.category();
            entity.cityId = validated.cityId();
            entity.location = validated.location();
            entity.durationMin = validated.duration();
            entity.period = validated.period();
            entity.description = input.description;
            entity.link = input.link;
            entity.providerId = validated.placeId();
            entity.cover = validated.coverId();
            entity.latitude = validated.latitude();
            entity.longitude = validated.longitude();
            entity.openingHours = Hours.encode(validated.hours());
            entity.rev++;

            trip.proposalRev++;
            trip.reviewRev++;
            trip.rev++;
            record(trip, accountId, "EDIT_PROPOSAL", entity.id, before, describe(entity));
            return entity;
        });
    }

    public void delete(long tripId, long accountId, long proposalId, long expectedRev, boolean confirm) {
        guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireOpen(trip);
            ProposalEntity entity = require(trip.id, proposalId);
            requireAuthorOrOrganiser(trip, membership, accountId, entity);
            if (entity.rev != expectedRev) {
                throw ApiException.preconditionFailed("VERSION_OUTDATED",
                        "The proposal changed since it was loaded.", entity.rev);
            }

            List<String> blocking = scheduledReferences(trip.id, entity.id);
            if (!blocking.isEmpty()) {
                throw ApiException.conflict("PROPOSAL_IN_USE",
                        "Remove every scheduled occurrence before deleting the proposal.", null, blocking);
            }
            long ballots = em.createQuery("select count(b) from BallotEntity b where b.proposalId = :proposal",
                            Long.class)
                    .setParameter("proposal", entity.id)
                    .getSingleResult();
            if (ballots > 0 && !confirm) {
                throw ApiException.conflict("CONFIRM_REQUIRED",
                        "The proposal already has votes; confirm the deletion.", null, null);
            }

            String before = describe(entity);
            em.createQuery("delete from BallotEntity b where b.proposalId = :proposal")
                    .setParameter("proposal", entity.id)
                    .executeUpdate();
            entity.deleted = true;
            entity.rev++;

            trip.proposalRev++;
            trip.ballotRev++;
            trip.reviewRev++;
            trip.rev++;
            record(trip, accountId, "DELETE_PROPOSAL", entity.id, before, null);
            return null;
        });
    }

    private Validated validate(TripEntity trip, long accountId, Views.ProposalInput input) {
        if (input == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the proposal fields.", null);
        }
        if (input.name == null || input.name.isBlank()) {
            throw ApiException.badRequest("INVALID_NAME", "Provide a name.", "name");
        }
        if (input.name.trim().length() > 255) {
            throw ApiException.badRequest("INVALID_NAME", "Use at most 255 characters.", "name");
        }
        if (input.category == null) {
            throw ApiException.badRequest("INVALID_CATEGORY", "Provide a category.", "category");
        }
        ProposalCategory category;
        try {
            category = ProposalCategory.valueOf(input.category);
        } catch (IllegalArgumentException failure) {
            throw ApiException.badRequest("INVALID_CATEGORY", "Provide a known category.", "category");
        }
        if (input.cityId == null) {
            throw ApiException.badRequest("INVALID_CITY", "Provide one trip city.", "cityId");
        }
        List<DestinationEntity> cities = em.createQuery("select d from DestinationEntity d "
                        + "where d.id = :id and d.tripId = :trip and d.retiredAt is null",
                        DestinationEntity.class)
                .setParameter("id", input.cityId)
                .setParameter("trip", trip.id)
                .getResultList();
        if (cities.isEmpty()) {
            throw ApiException.notFound("CITY_NOT_FOUND", "The city is not part of this trip.");
        }
        if (input.location == null || input.location.isBlank()) {
            throw ApiException.badRequest("INVALID_LOCATION", "Provide a location.", "location");
        }
        if (input.durationMinutes == null || input.durationMinutes <= 0) {
            throw ApiException.badRequest("INVALID_DURATION",
                    "Provide a positive duration in whole minutes.", "durationMinutes");
        }
        ProposalPeriod period = ProposalPeriod.ANY;
        if (input.period != null) {
            try {
                period = ProposalPeriod.valueOf(input.period);
            } catch (IllegalArgumentException failure) {
                throw ApiException.badRequest("INVALID_PERIOD", "Provide a known period.", "period");
            }
        }
        if (input.coverId != null) {
            media.requireOwned(accountId, input.coverId);
        }
        java.math.BigDecimal latitude = input.latitude == null ? null
                : java.math.BigDecimal.valueOf(input.latitude);
        java.math.BigDecimal longitude = input.longitude == null ? null
                : java.math.BigDecimal.valueOf(input.longitude);
        if (latitude != null && (latitude.doubleValue() < -90 || latitude.doubleValue() > 90)) {
            throw ApiException.unprocessable("INVALID_COORDINATES", "Latitude is out of range.", "latitude");
        }
        if (longitude != null && (longitude.doubleValue() < -180 || longitude.doubleValue() > 180)) {
            throw ApiException.unprocessable("INVALID_COORDINATES", "Longitude is out of range.", "longitude");
        }
        java.util.List<String> hours = new java.util.ArrayList<>();
        if (input.hours != null) {
            for (String line : input.hours) {
                if (line == null || line.isBlank()) {
                    continue;
                }
                String clean = line.trim();
                if (clean.length() > 255) {
                    throw ApiException.badRequest("INVALID_HOURS",
                            "Opening hours lines must be at most 255 characters.", "hours");
                }
                hours.add(clean);
                if (hours.size() > 14) {
                    throw ApiException.badRequest("INVALID_HOURS",
                            "Provide at most 14 opening hours lines.", "hours");
                }
            }
        }
        return new Validated(input.name.trim(), category, input.cityId, input.location.trim(),
                input.durationMinutes, period, input.placeId, input.coverId, latitude, longitude,
                hours.isEmpty() ? null : java.util.List.copyOf(hours));
    }

    /** Proposals of the same city that share the name or the location. */
    private List<String> similar(long tripId, Long cityId, String name, String location, Long selfId) {
        List<ProposalEntity> candidates = em.createQuery("select p from ProposalEntity p "
                        + "where p.tripId = :trip and p.cityId = :city and p.deleted = false order by p.id",
                        ProposalEntity.class)
                .setParameter("trip", tripId)
                .setParameter("city", cityId)
                .getResultList();
        List<String> found = new ArrayList<>();
        for (ProposalEntity candidate : candidates) {
            if (selfId != null && selfId.equals(candidate.id)) {
                continue;
            }
            if (normalise(candidate.name).equals(normalise(name))
                    || normalise(candidate.location).equals(normalise(location))) {
                found.add("proposal " + candidate.id + " (" + candidate.name + ")");
            }
        }
        return found;
    }

    private List<String> scheduledReferences(long tripId, long proposalId) {
        List<OccurrenceEntity> items = em.createQuery("select o from OccurrenceEntity o "
                        + "where o.tripId = :trip and o.proposalId = :proposal order by o.id",
                        OccurrenceEntity.class)
                .setParameter("trip", tripId)
                .setParameter("proposal", proposalId)
                .getResultList();
        List<String> blocking = new ArrayList<>();
        for (OccurrenceEntity item : items) {
            blocking.add("item " + item.id);
        }
        return blocking;
    }

    private MembershipEntity requireMember(TripEntity trip, long accountId) {
        MembershipEntity membership = access.findActiveMembership(trip.id, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return membership;
    }

    private void requireAuthorOrOrganiser(TripEntity trip, MembershipEntity membership, long accountId,
                                          ProposalEntity proposal) {
        if (Objects.equals(proposal.author, membership.id) || Objects.equals(trip.organiser, accountId)) {
            return;
        }
        throw ApiException.forbidden("NOT_PROPOSAL_AUTHOR",
                "Only the author or the organiser may change this proposal.");
    }

    /** Proposals stay editable while collecting, scheduling and during travel for future slots. */
    private void requireOpen(TripEntity trip) {
        if (trip.state != TripState.COLLECTING && trip.state != TripState.SCHEDULING
                && trip.state != TripState.ONGOING) {
            throw ApiException.conflict("STATE_NOT_ALLOWED",
                    "Proposals cannot be changed in this state.", null, null);
        }
    }

    private void record(TripEntity trip, long accountId, String action, Long proposalId,
                        String before, String after) {
        TripChangeEntity change = new TripChangeEntity();
        change.tripId = trip.id;
        change.actor = accountId;
        change.action = action;
        change.target = "proposal:" + proposalId;
        change.source = TripChangeEntity.SOURCE_MANUAL;
        change.beforeJson = before;
        change.afterJson = after;
        change.planRev = trip.planRev;
        change.happenedAt = Times.now(clock);
        em.persist(change);
    }

    private String describe(ProposalEntity entity) {
        return JsonText.object(
                "name", entity.name,
                "category", entity.category == null ? null : entity.category.name(),
                "cityId", String.valueOf(entity.cityId),
                "location", entity.location,
                "durationMinutes", String.valueOf(entity.durationMin),
                "period", entity.period == null ? null : entity.period.name());
    }

    private String normalise(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }
}
