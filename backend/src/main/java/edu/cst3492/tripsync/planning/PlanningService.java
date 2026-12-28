package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.collaboration.NoticeService;
import edu.cst3492.tripsync.itinerary.ItineraryViews;
import edu.cst3492.tripsync.itinerary.OccurrenceEntity;
import edu.cst3492.tripsync.itinerary.ScheduleValidator;
import edu.cst3492.tripsync.itinerary.TimePointResolver;
import edu.cst3492.tripsync.itinerary.TripChangeEntity;
import edu.cst3492.tripsync.membership.MembershipEntity;
import edu.cst3492.tripsync.membership.MembershipService;
import edu.cst3492.tripsync.membership.MembershipStatus;
import edu.cst3492.tripsync.proposal.ProposalCategory;
import edu.cst3492.tripsync.proposal.ProposalEntity;
import edu.cst3492.tripsync.proposal.ProposalPeriod;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Idempotency;
import edu.cst3492.tripsync.shared.JsonText;
import edu.cst3492.tripsync.shared.Times;
import edu.cst3492.tripsync.shared.TripWriteGuard;
import edu.cst3492.tripsync.shared.Views;
import edu.cst3492.tripsync.trip.DestinationEntity;
import edu.cst3492.tripsync.trip.TripEntity;
import edu.cst3492.tripsync.trip.TripState;
import edu.cst3492.tripsync.voting.VotingService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;

/**
 * M08 planning agent persistence and orchestration: private thread, background jobs, candidates,
 * shared snapshots and the single apply path. External model and map calls always happen outside
 * the trip lock; this service only touches the database and Java checks.
 */
@ApplicationScoped
public class PlanningService {

    public record AskStart(long conversationId, long epoch) {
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
    private MembershipService members;

    @Inject
    private VotingService voting;

    @Inject
    private NoticeService notices;

    @Inject
    private Clock clock;

    // ------------------------------------------------------------------ thread

    @Transactional
    public AskStart startAsk(long tripId, long accountId, String text) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        requireThreadWritable(trip);
        if (text == null || text.isBlank()) {
            throw ApiException.badRequest("TEXT_REQUIRED", "Write a message.", "text");
        }
        if (text.trim().length() > 4000) {
            throw ApiException.badRequest("TEXT_TOO_LONG", "Use at most 4000 characters.", "text");
        }
        ConversationEntity conversation = conversation(membership.id, true);
        append(conversation, ChatMessageEntity.ROLE_USER, text.trim());
        conversation.updatedAt = Times.now(clock);
        return new AskStart(conversation.id, conversation.epoch);
    }

    @Transactional
    public PlanningViews.Message finishAsk(long conversationId, long epoch, String reply) {
        ConversationEntity conversation = em.find(ConversationEntity.class, conversationId);
        if (conversation == null || conversation.epoch != epoch) {
            throw ApiException.conflict("THREAD_CLEARED", "The conversation was cleared while replying.", null, null);
        }
        ChatMessageEntity message = append(conversation, ChatMessageEntity.ROLE_ASSISTANT, reply);
        conversation.updatedAt = Times.now(clock);
        return messageView(message);
    }

    @Transactional
    public List<PlanningViews.Message> thread(long tripId, long accountId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        List<PlanningViews.Message> views = new ArrayList<>();
        ConversationEntity conversation = conversation(membership.id, false);
        if (conversation == null) {
            return views;
        }
        List<ChatMessageEntity> rows = em.createQuery("select m from ChatMessageEntity m "
                        + "where m.threadId = :thread and m.epoch = :epoch order by m.createdAt, m.id",
                        ChatMessageEntity.class)
                .setParameter("thread", conversation.id)
                .setParameter("epoch", conversation.epoch)
                .getResultList();
        for (ChatMessageEntity row : rows) {
            views.add(messageView(row));
        }
        return views;
    }

    public void clearThread(long tripId, long accountId) {
        guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            ConversationEntity conversation = conversation(membership.id, false);
            if (conversation != null) {
                em.createQuery("delete from ChatMessageEntity m where m.threadId = :thread")
                        .setParameter("thread", conversation.id)
                        .executeUpdate();
                conversation.epoch++;
                conversation.updatedAt = Times.now(clock);
            }
            // Clearing cancels pending or running generation; saved candidates and applied history stay.
            List<PlanningJobEntity> active = em.createQuery("select j from PlanningJobEntity j "
                            + "where j.memberId = :member and j.state in :states", PlanningJobEntity.class)
                    .setParameter("member", membership.id)
                    .setParameter("states", List.of(PlanningJobEntity.PENDING, PlanningJobEntity.RUNNING))
                    .getResultList();
            for (PlanningJobEntity job : active) {
                job.state = PlanningJobEntity.CANCELLED;
                job.finishedAt = Times.now(clock);
                job.step = "CANCELLED";
            }
            releaseSlot(membership.id);
            return null;
        });
    }

    private void requireThreadWritable(TripEntity trip) {
        if (trip.state == TripState.COMPLETED || trip.state == TripState.CANCELLED) {
            throw ApiException.conflict("STATE_NOT_ALLOWED",
                    "Closed trips keep history only; the assistant is unavailable.", null, null);
        }
    }

    private ChatMessageEntity append(ConversationEntity conversation, String role, String content) {
        ChatMessageEntity message = new ChatMessageEntity();
        message.threadId = conversation.id;
        message.epoch = conversation.epoch;
        message.role = role;
        message.content = content;
        message.createdAt = Times.now(clock);
        em.persist(message);
        em.flush();
        return message;
    }

    private PlanningViews.Message messageView(ChatMessageEntity entity) {
        PlanningViews.Message view = new PlanningViews.Message();
        view.role = entity.role;
        view.content = entity.content;
        view.at = Times.iso(entity.createdAt);
        return view;
    }

    private ConversationEntity conversation(long membershipId, boolean create) {
        List<ConversationEntity> found = em.createQuery("select c from ConversationEntity c "
                        + "where c.memberId = :member", ConversationEntity.class)
                .setParameter("member", membershipId)
                .getResultList();
        if (!found.isEmpty()) {
            return found.get(0);
        }
        if (!create) {
            return null;
        }
        ConversationEntity conversation = new ConversationEntity();
        conversation.memberId = membershipId;
        conversation.epoch = 0;
        conversation.updatedAt = Times.now(clock);
        em.persist(conversation);
        em.flush();
        return conversation;
    }

    // ------------------------------------------------------------------ context

    /** Read-only snapshot of the trip for planners, tools and draft evaluation. */
    @Transactional
    public PlanContext context(long tripId, long accountId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        return buildContext(trip, membership);
    }

    private PlanContext buildContext(TripEntity trip, MembershipEntity membership) {
        PlanContext ctx = new PlanContext();
        ctx.tripId = trip.id;
        ctx.zone = trip.zone;
        ctx.startDay = trip.startDay;
        ctx.endDay = trip.endDay;
        ctx.windowStart = trip.windowStart;
        ctx.windowEnd = trip.windowEnd;
        ctx.days = trip.days;
        ctx.state = trip.state == null ? null : trip.state.name();
        ctx.planRev = trip.planRev;
        ctx.rosterRev = trip.rosterRev;
        ctx.ballotRev = trip.ballotRev;
        ctx.ownerName = membership == null ? null : membership.id.toString();

        List<DestinationEntity> destinations = em.createQuery("select d from DestinationEntity d "
                        + "where d.tripId = :trip and d.retiredAt is null order by d.ordinal, d.id",
                        DestinationEntity.class)
                .setParameter("trip", trip.id)
                .getResultList();
        for (DestinationEntity destination : destinations) {
            PlanContext.CityInfo city = new PlanContext.CityInfo();
            city.id = destination.id;
            city.name = destination.name;
            city.zone = destination.zone;
            ctx.cities.add(city);
        }

        List<OccurrenceEntity> items = em.createQuery("select o from OccurrenceEntity o where o.tripId = :trip "
                        + "order by o.startUtc", OccurrenceEntity.class)
                .setParameter("trip", trip.id)
                .getResultList();
        Set<Long> scheduledIds = new HashSet<>();
        for (OccurrenceEntity item : items) {
            scheduledIds.add(item.proposalId);
            PlanContext.ItemInfo info = new PlanContext.ItemInfo();
            info.id = item.id;
            info.proposalId = item.proposalId;
            info.startLocal = item.startLocal;
            info.endLocal = item.endLocal;
            info.startUtc = item.startUtc;
            info.endUtc = item.endUtc;
            info.startZone = item.startZone;
            info.endZone = item.endZone;
            info.fromCity = item.fromCity;
            info.toCity = item.toCity;
            info.fromPlace = item.fromPlace;
            info.toPlace = item.toPlace;
            ProposalEntity proposal = em.find(ProposalEntity.class, item.proposalId);
            info.name = proposal == null ? "activity " + item.proposalId : proposal.name;
            info.category = proposal == null || proposal.category == null ? "OTHER" : proposal.category.name();
            ctx.items.add(info);
        }

        List<ProposalEntity> proposals = em.createQuery("select p from ProposalEntity p "
                        + "where p.tripId = :trip and p.deleted = false order by p.id", ProposalEntity.class)
                .setParameter("trip", trip.id)
                .getResultList();
        for (ProposalEntity proposal : proposals) {
            PlanContext.ProposalInfo info = new PlanContext.ProposalInfo();
            info.id = proposal.id;
            info.name = proposal.name;
            info.category = proposal.category == null ? "OTHER" : proposal.category.name();
            info.cityId = proposal.cityId;
            info.location = proposal.location;
            info.durationMinutes = proposal.durationMin;
            info.period = proposal.period == null ? "ANY" : proposal.period.name();
            info.latitude = proposal.latitude;
            info.longitude = proposal.longitude;
            info.hours = edu.cst3492.tripsync.shared.Hours.decode(proposal.openingHours);
            info.description = proposal.description;
            info.link = proposal.link;
            info.scheduled = scheduledIds.contains(proposal.id);
            Views.Votes votes = voting.votes(trip.id, proposal.id);
            info.score = votes.score;
            info.grade = votes.grade;
            info.turnout = votes.turnout;
            AccountEntity author = null;
            MembershipEntity authorMember = em.find(MembershipEntity.class, proposal.author);
            if (authorMember != null) {
                author = em.find(AccountEntity.class, authorMember.userId);
            }
            info.author = author == null ? null : author.displayName;
            ctx.proposals.add(info);
        }
        return ctx;
    }

    // ------------------------------------------------------------------ jobs

    public PlanningViews.Job submitJob(long tripId, long accountId, PlanningViews.Plan plan,
                                       String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            if (!trip.hasDates()) {
                throw ApiException.conflict("DATES_NOT_SET", "Choose the trip dates first.", null, null);
            }
            if (trip.state != TripState.SCHEDULING && trip.state != TripState.ONGOING) {
                throw ApiException.conflict("STATE_NOT_ALLOWED",
                        "Planning changes are only possible while scheduling or during travel.", null, null);
            }
            validatePlan(plan);
            String replay = idempotency.replay(accountId, "submitJob", key, fingerprint);
            if (replay != null) {
                return jobView(em.find(PlanningJobEntity.class, Long.parseLong(replay)));
            }
            List<JobSlotEntity> slot = em.createQuery("select s from JobSlotEntity s where s.memberId = :member",
                            JobSlotEntity.class)
                    .setParameter("member", membership.id)
                    .getResultList();
            if (!slot.isEmpty()) {
                throw ApiException.conflict("JOB_ACTIVE",
                        "One planning job per member is already pending or running.", null, null);
            }
            ConversationEntity conversation = conversation(membership.id, true);
            PlanningJobEntity job = new PlanningJobEntity();
            job.memberId = membership.id;
            job.state = PlanningJobEntity.PENDING;
            job.source = plan.source;
            job.step = "QUEUED";
            job.requestJson = PlanCodec.planToJson(plan);
            job.baseJson = PlanCodec.dependenciesToJson(trip.planRev, trip.rosterRev, trip.ballotRev,
                    plan.mode, plan.day);
            job.epoch = conversation.epoch;
            job.createdAt = Times.now(clock);
            em.persist(job);
            em.flush();
            JobSlotEntity slotRow = new JobSlotEntity();
            slotRow.memberId = membership.id;
            slotRow.jobId = job.id;
            em.persist(slotRow);
            idempotency.record(accountId, "submitJob", key, fingerprint, String.valueOf(job.id));
            return jobView(job);
        });
    }

    private void validatePlan(PlanningViews.Plan plan) {
        if (plan == null) {
            throw ApiException.badRequest("INVALID_BODY", "Provide the planning request.", null);
        }
        if (plan.mode == null || !(plan.mode.equals("FULL") || plan.mode.equals("LOCAL") || plan.mode.equals("BULK"))) {
            throw ApiException.badRequest("INVALID_MODE", "Provide FULL, LOCAL or BULK.", "mode");
        }
        if (plan.source == null || !(plan.source.equals("AGENT") || plan.source.equals("JAVA"))) {
            throw ApiException.badRequest("INVALID_SOURCE", "Provide AGENT or JAVA.", "source");
        }
        if (plan.instruction == null) {
            plan.instruction = "";
        }
        if ("AGENT".equals(plan.source) && plan.instruction.isBlank()) {
            throw ApiException.badRequest("INSTRUCTION_REQUIRED", "Describe what to plan.", "instruction");
        }
        if (plan.instruction.length() > 2000) {
            throw ApiException.badRequest("INSTRUCTION_TOO_LONG", "Use at most 2000 characters.", "instruction");
        }
    }

    @Transactional
    public List<PlanningViews.Job> jobs(long tripId, long accountId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        List<PlanningJobEntity> rows = em.createQuery("select j from PlanningJobEntity j "
                        + "where j.memberId = :member order by j.id desc", PlanningJobEntity.class)
                .setParameter("member", membership.id)
                .setMaxResults(50)
                .getResultList();
        List<PlanningViews.Job> views = new ArrayList<>();
        for (PlanningJobEntity row : rows) {
            views.add(jobView(row));
        }
        return views;
    }

    @Transactional
    public PlanningViews.Job job(long tripId, long accountId, long jobId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        PlanningJobEntity job = em.find(PlanningJobEntity.class, jobId);
        if (job == null || job.memberId == null || job.memberId.longValue() != membership.id) {
            throw ApiException.notFound("JOB_NOT_FOUND", "The planning job is not available.");
        }
        return jobView(job);
    }

    @Transactional
    public PlanningViews.Job cancelJob(long tripId, long accountId, long jobId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        PlanningJobEntity job = em.find(PlanningJobEntity.class, jobId, LockModeType.PESSIMISTIC_WRITE);
        if (job == null || job.memberId == null || job.memberId.longValue() != membership.id) {
            throw ApiException.notFound("JOB_NOT_FOUND", "The planning job is not available.");
        }
        if (PlanningJobEntity.PENDING.equals(job.state) || PlanningJobEntity.RUNNING.equals(job.state)) {
            job.state = PlanningJobEntity.CANCELLED;
            job.finishedAt = Times.now(clock);
            job.step = "CANCELLED";
            releaseSlot(membership.id);
        }
        return jobView(job);
    }

    @Transactional
    public PlanningDeadline deadline(long jobId) {
        PlanningJobEntity job = em.find(PlanningJobEntity.class, jobId);
        return new PlanningDeadline(clock, job.createdAt);
    }

    @Transactional
    public boolean markRunning(long jobId) {
        PlanningJobEntity job = em.find(PlanningJobEntity.class, jobId, LockModeType.PESSIMISTIC_WRITE);
        if (job == null || !PlanningJobEntity.PENDING.equals(job.state)) {
            return false;
        }
        job.state = PlanningJobEntity.RUNNING;
        job.step = "PLANNING";
        return true;
    }

    @Transactional
    public boolean failJob(long jobId, String code) {
        PlanningJobEntity job = em.find(PlanningJobEntity.class, jobId, LockModeType.PESSIMISTIC_WRITE);
        if (job == null || !(PlanningJobEntity.PENDING.equals(job.state)
                || PlanningJobEntity.RUNNING.equals(job.state))) {
            return false; // Never release the slot of a replacement job.
        }
        job.state = PlanningJobEntity.FAILED;
        job.failure = code;
        job.step = "FAILED";
        job.finishedAt = Times.now(clock);
        releaseSlot(job.memberId);
        return true;
    }

    /**
     * Stores the finished draft as a candidate. Runs in the trip lock so that it sees the latest plan
     * revision; late results for a cleared thread or cancelled job are discarded.
     */
    public Long completeJob(long jobId, long tripId, PlanningViews.Draft draft) {
        return guard.inTrip(tripId, trip -> {
            PlanningJobEntity job = em.find(PlanningJobEntity.class, jobId, LockModeType.PESSIMISTIC_WRITE);
            if (job == null || !PlanningJobEntity.RUNNING.equals(job.state)) {
                return null;
            }
            MembershipEntity membership = em.find(MembershipEntity.class, job.memberId);
            ConversationEntity conversation = membership == null ? null : conversation(membership.id, false);
            boolean threadCleared = conversation == null || conversation.epoch != job.epoch;
            boolean memberGone = membership == null || membership.status != MembershipStatus.ACTIVE;
            boolean stateClosed = trip.state != TripState.SCHEDULING && trip.state != TripState.ONGOING;
            if (threadCleared || memberGone || stateClosed) {
                job.state = PlanningJobEntity.CANCELLED;
                job.step = "CANCELLED";
                job.finishedAt = Times.now(clock);
                releaseSlot(job.memberId);
                return null;
            }
            PlanContext ctx = buildContext(trip, membership);
            draft.warnings = PlanEvaluator.evaluate(ctx, draft.changes);

            CandidateEntity candidate = new CandidateEntity();
            candidate.owner = membership.id;
            candidate.jobId = job.id;
            candidate.state = CandidateEntity.READY;
            candidate.source = job.source;
            candidate.payload = PlanCodec.draftToJson(draft);
            candidate.dependencies = job.baseJson;
            new PlanningDeadline(clock, job.createdAt).check();
            candidate.createdAt = Times.now(clock);
            em.persist(candidate);
            em.flush();

            job.state = PlanningJobEntity.COMPLETED;
            job.step = "DONE";
            job.finishedAt = Times.now(clock);
            releaseSlot(job.memberId);
            notices.notifyUser(membership.userId, trip.id, NoticeService.JOB,
                    "/trips/" + trip.id + "?candidate=" + candidate.id);
            return candidate.id;
        });
    }

    private void releaseSlot(Long memberId) {
        em.createQuery("delete from JobSlotEntity s where s.memberId = :member")
                .setParameter("member", memberId)
                .executeUpdate();
    }

    private PlanningViews.Job jobView(PlanningJobEntity job) {
        PlanningViews.Job view = new PlanningViews.Job();
        view.id = job.id;
        view.state = job.state;
        view.step = job.step;
        view.error = job.failure;
        view.request = PlanCodec.planFromJson(job.requestJson);
        List<CandidateEntity> candidates = em.createQuery("select c from CandidateEntity c "
                        + "where c.jobId = :job order by c.id desc", CandidateEntity.class)
                .setParameter("job", job.id)
                .setMaxResults(1)
                .getResultList();
        if (!candidates.isEmpty()) {
            view.candidateId = candidates.get(0).id;
        }
        return view;
    }

    // ------------------------------------------------------------------ candidates

    @Transactional
    public List<PlanningViews.Candidate> candidates(long tripId, long accountId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        List<CandidateEntity> rows = em.createQuery("select c from CandidateEntity c "
                        + "where c.owner = :owner and c.state <> :discarded order by c.id desc", CandidateEntity.class)
                .setParameter("owner", membership.id)
                .setParameter("discarded", CandidateEntity.DISCARDED)
                .getResultList();
        List<PlanningViews.Candidate> views = new ArrayList<>();
        for (CandidateEntity row : rows) {
            views.add(candidateView(row, trip));
        }
        return views;
    }

    @Transactional
    public PlanningViews.Candidate candidate(long tripId, long accountId, long candidateId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        CandidateEntity candidate = requireOwnCandidate(membership, candidateId);
        return candidateView(candidate, trip);
    }

    @Transactional
    public void discardCandidate(long tripId, long accountId, long candidateId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        CandidateEntity candidate = requireOwnCandidate(membership, candidateId);
        if (CandidateEntity.APPLIED.equals(candidate.state)) {
            throw ApiException.conflict("CANDIDATE_APPLIED",
                    "An applied candidate stays in history and cannot be discarded.", null, null);
        }
        candidate.state = CandidateEntity.DISCARDED;
    }

    public PlanningViews.Snapshot shareCandidate(long tripId, long accountId, long candidateId,
                                                 String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            CandidateEntity candidate = requireOwnCandidate(membership, candidateId);
            if (CandidateEntity.DISCARDED.equals(candidate.state)) {
                throw ApiException.conflict("CANDIDATE_DISCARDED", "A discarded candidate cannot be shared.", null, null);
            }
            String replay = idempotency.replay(accountId, "shareCandidate", key, fingerprint);
            if (replay != null) {
                SharedPlanEntity existing = em.find(SharedPlanEntity.class, Long.parseLong(replay));
                return snapshotView(existing, trip);
            }
            SharedPlanEntity share = new SharedPlanEntity();
            share.candidateId = candidate.id;
            share.owner = membership.id;
            // Sanitised snapshot: only the fixed plan payload, never prompts or private task details.
            share.snapshot = candidate.payload;
            share.sharedAt = Times.now(clock);
            em.persist(share);
            em.flush();
            trip.everShared = true;
            trip.rev++;
            notices.notifyMembers(trip, accountId, NoticeService.SHARE,
                    "/trips/" + trip.id + "?share=" + share.id);
            idempotency.record(accountId, "shareCandidate", key, fingerprint, String.valueOf(share.id));
            return snapshotView(share, trip);
        });
    }

    private CandidateEntity requireOwnCandidate(MembershipEntity membership, long candidateId) {
        CandidateEntity candidate = em.find(CandidateEntity.class, candidateId);
        if (candidate == null || candidate.owner == null || candidate.owner.longValue() != membership.id) {
            throw ApiException.notFound("CANDIDATE_NOT_FOUND", "The candidate is not available.");
        }
        return candidate;
    }

    private PlanningViews.Candidate candidateView(CandidateEntity entity, TripEntity trip) {
        long[] deps = PlanCodec.dependenciesFromJson(entity.dependencies);
        String state = entity.state;
        String impact = "VALID";
        if (!CandidateEntity.APPLIED.equals(state) && !CandidateEntity.DISCARDED.equals(state)) {
            if (deps[0] != trip.planRev) {
                state = CandidateEntity.OUTDATED;
                impact = "OUTDATED";
            } else if (deps[1] != trip.rosterRev || deps[2] != trip.ballotRev) {
                impact = "ADVISORY";
            }
        }
        return candidateView(entity.id, state, entity.source, entity.payload, deps[0], impact);
    }

    private PlanningViews.Candidate candidateView(long id, String state, String source, String payload,
                                                  long planVersion, String impact) {
        PlanningViews.Draft draft = PlanCodec.draftFromJson(payload);
        PlanningViews.Candidate view = new PlanningViews.Candidate();
        view.id = id;
        view.state = state;
        view.source = source;
        view.planVersion = planVersion;
        view.changes = draft.changes;
        view.warnings = draft.warnings;
        view.omitted = draft.omitted;
        view.impact = impact;
        return view;
    }

    // ------------------------------------------------------------------ apply

    public Views.Itinerary applyCandidate(long tripId, long accountId, long candidateId,
                                          PlanningViews.Apply body, String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireEditable(trip);
            CandidateEntity candidate = requireOwnCandidate(membership, candidateId);
            String replay = idempotency.replay(accountId, "applyCandidate", key, fingerprint);
            if (replay != null) {
                return itineraryView(trip);
            }
            if (body == null || !Boolean.TRUE.equals(body.confirm)) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm applying the candidate.", "confirm");
            }
            if (CandidateEntity.APPLIED.equals(candidate.state)) {
                throw ApiException.conflict("CANDIDATE_APPLIED", "This candidate was already applied.", null, null);
            }
            if (!CandidateEntity.READY.equals(candidate.state)) {
                throw ApiException.conflict("CANDIDATE_NOT_READY",
                        "Only a ready candidate can be applied.", null, null);
            }
            long[] deps = PlanCodec.dependenciesFromJson(candidate.dependencies);
            if (deps[0] != trip.planRev) {
                throw ApiException.conflict("OUTDATED",
                        "The plan changed since this candidate was created.", trip.planRev, null);
            }
            if (body.planVersion == null || body.planVersion != trip.planRev) {
                throw ApiException.conflict("OUTDATED",
                        "Refresh the preview before applying.", trip.planRev, null);
            }
            PlanningViews.Draft draft = PlanCodec.draftFromJson(candidate.payload);
            applyDraft(trip, membership, accountId, draft, body.acknowledge, candidate.source);
            candidate.state = CandidateEntity.APPLIED;
            idempotency.record(accountId, "applyCandidate", key, fingerprint, "candidate:" + candidate.id);
            return itineraryView(trip);
        });
    }

    public Views.Itinerary applyShare(long tripId, long accountId, long shareId, PlanningViews.Apply body,
                                      String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            requireEditable(trip);
            SharedPlanEntity share = requireShare(tripId, shareId);
            String replay = idempotency.replay(accountId, "applyShare", key, fingerprint);
            if (replay != null) {
                return itineraryView(trip);
            }
            if (body == null || !Boolean.TRUE.equals(body.confirm)) {
                throw ApiException.badRequest("CONFIRM_REQUIRED", "Confirm applying the shared plan.", "confirm");
            }
            if (body.planVersion == null || body.planVersion != trip.planRev) {
                throw ApiException.conflict("OUTDATED",
                        "Refresh the preview before applying.", trip.planRev, null);
            }
            CandidateEntity source = em.find(CandidateEntity.class, share.candidateId);
            PlanningViews.Draft draft = PlanCodec.draftFromJson(share.snapshot);
            applyDraft(trip, membership, accountId, draft, body.acknowledge,
                    source == null ? "AGENT" : source.source);
            idempotency.record(accountId, "applyShare", key, fingerprint, "share:" + share.id);
            return itineraryView(trip);
        });
    }

    private static String legacyNewId(String id) {
        return id != null && id.matches(".*-new\\d+$") ? id.replaceFirst("new\\d+$", "new") : id;
    }

    private static String legacyDuplicateId(String id) {
        if (id == null || !id.startsWith("DUPLICATE-")) {
            return id;
        }
        int second = id.indexOf('-', "DUPLICATE-".length());
        return second > 0 ? id.substring(0, second) : id;
    }

    private void applyDraft(TripEntity trip, MembershipEntity membership, long accountId,
                            PlanningViews.Draft draft, List<String> acknowledge, String source) {
        PlanContext ctx = buildContext(trip, membership);
        List<Views.Warning> warnings = PlanEvaluator.evaluate(ctx, draft.changes);
        List<String> errors = warnings.stream()
                .filter(warning -> ScheduleValidator.LEVEL_ERROR.equals(warning.level))
                .map(warning -> warning.message)
                .toList();
        if (!errors.isEmpty()) {
            throw ApiException.conflict("SCHEDULE_CONFLICT",
                    "The candidate conflicts with the current schedule.", null, errors);
        }
        List<String> acknowledged = acknowledge == null ? List.of() : acknowledge;
        // Candidates saved before draft items got positional warning ids stored every new entry
        // as "…-new". Accept that acknowledgement for their recomputed "…-new1" style ids so an
        // existing candidate stays applicable; fresh candidates only accept their exact ids.
        // The same applies to old DUPLICATE-<proposalId> acknowledgements now that each repeated
        // pair carries its own id.
        boolean legacyDraftIds = draft.warnings != null && draft.warnings.stream()
                .anyMatch(warning -> warning.id != null && warning.id.matches(".*-new$"));
        boolean legacyDuplicateIds = draft.warnings != null && draft.warnings.stream()
                .anyMatch(warning -> warning.id != null && warning.id.matches("^DUPLICATE-\\d+$"));
        List<String> missing = warnings.stream()
                .filter(warning -> ScheduleValidator.LEVEL_WARNING.equals(warning.level))
                .map(warning -> warning.id)
                .filter(id -> !acknowledged.contains(id)
                        && !(legacyDraftIds && acknowledged.contains(legacyNewId(id)))
                        && !(legacyDuplicateIds && id.startsWith("DUPLICATE-")
                                && acknowledged.contains(legacyDuplicateId(id))))
                .toList();
        if (!missing.isEmpty()) {
            throw ApiException.conflict("ACK_REQUIRED", "Acknowledge the warnings before applying.", null, missing);
        }

        LocalDateTime now = Times.now(clock);
        for (PlanningViews.Change change : draft.changes) {
            if ("KEEP".equals(change.kind)) {
                continue;
            }
            if ("REMOVE".equals(change.kind)) {
                OccurrenceEntity item = requireItem(trip.id, change.itemId);
                if (trip.state == TripState.ONGOING && !item.startUtc.isAfter(now)) {
                    throw ApiException.conflict("PAST_ACTIVITY",
                            "Only activities that have not started can be changed.", null, null);
                }
                String before = describe(item);
                em.remove(item);
                recordChange(trip, accountId, "REMOVE_ITEM", item.id, before, null, source);
            } else if ("MOVE".equals(change.kind)) {
                OccurrenceEntity item = requireItem(trip.id, change.itemId);
                TimePointResolver.Resolved start = resolve(change.start, "start.local");
                TimePointResolver.Resolved end = resolve(change.end, "end.local");
                if (trip.state == TripState.ONGOING
                        && (!item.startUtc.isAfter(now) || !start.utc().isAfter(now))) {
                    throw ApiException.conflict("PAST_ACTIVITY",
                            "Only activities that have not started can be changed.", null, null);
                }
                requireCity(trip.id, change.start.cityId);
                requireCity(trip.id, change.end.cityId);
                String before = describe(item);
                item.startLocal = start.local();
                item.endLocal = end.local();
                item.startUtc = start.utc();
                item.endUtc = end.utc();
                item.startZone = change.start.zone;
                item.endZone = change.end.zone;
                item.fromCity = change.start.cityId;
                item.fromPlace = change.start.place.trim();
                item.toCity = change.end.cityId;
                item.toPlace = change.end.place.trim();
                item.rev++;
                recordChange(trip, accountId, "EDIT_ITEM", item.id, before, describe(item), source);
            } else if ("ADD".equals(change.kind)) {
                TimePointResolver.Resolved start = resolve(change.start, "start.local");
                TimePointResolver.Resolved end = resolve(change.end, "end.local");
                if (trip.state == TripState.ONGOING && !start.utc().isAfter(now)) {
                    throw ApiException.conflict("PAST_ACTIVITY",
                            "Only activities that have not started can be changed.", null, null);
                }
                ProposalEntity proposal = resolveProposal(trip, membership, change, source, start, end);
                requireCity(trip.id, change.start.cityId);
                requireCity(trip.id, change.end.cityId);
                OccurrenceEntity item = new OccurrenceEntity();
                item.tripId = trip.id;
                item.proposalId = proposal.id;
                item.fromCity = change.start.cityId;
                item.toCity = change.end.cityId;
                item.fromPlace = change.start.place.trim();
                item.toPlace = change.end.place.trim();
                item.startLocal = start.local();
                item.endLocal = end.local();
                item.startZone = change.start.zone;
                item.endZone = change.end.zone;
                item.startUtc = start.utc();
                item.endUtc = end.utc();
                item.notes = null;
                item.rev = 1;
                em.persist(item);
                em.flush();
                recordChange(trip, accountId, "ADD_ITEM", item.id, null, describe(item), source);
            } else {
                throw ApiException.badRequest("INVALID_CHANGE", "Unknown change kind: " + change.kind, null);
            }
        }
        trip.planRev++;
        trip.reviewRev++;
        trip.rev++;
    }

    private ProposalEntity resolveProposal(TripEntity trip, MembershipEntity membership,
                                           PlanningViews.Change change, String source,
                                           TimePointResolver.Resolved start, TimePointResolver.Resolved end) {
        if (change.proposalId != null) {
            ProposalEntity proposal = em.find(ProposalEntity.class, change.proposalId);
            if (proposal == null || proposal.tripId == null || proposal.tripId.longValue() != trip.id
                    || proposal.deleted) {
                throw ApiException.notFound("PROPOSAL_NOT_FOUND", "A candidate refers to a missing proposal.");
            }
            return proposal;
        }
        if (change.newActivity == null) {
            throw ApiException.badRequest("INVALID_CHANGE", "An added activity needs a proposal or newActivity.", null);
        }
        Views.ProposalInput input = change.newActivity;
        String location = input.location == null || input.location.isBlank() ? change.start.place : input.location;
        if (input.name == null || input.name.isBlank() || location == null || location.isBlank()
                || input.cityId == null) {
            throw ApiException.badRequest("INVALID_CHANGE", "A new activity is missing required fields.", null);
        }
        // Models and shared snapshots may omit the category or the duration; derive them from the
        // change instead of rejecting an otherwise applicable plan.
        ProposalCategory category = ProposalCategory.OTHER;
        if (input.category != null && !input.category.isBlank()) {
            try {
                category = ProposalCategory.valueOf(input.category.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException failure) {
                category = ProposalCategory.OTHER;
            }
        }
        int durationMinutes;
        if (input.durationMinutes != null && input.durationMinutes > 0) {
            durationMinutes = input.durationMinutes;
        } else {
            long minutes = java.time.Duration.between(start.utc(), end.utc()).toMinutes();
            if (minutes <= 0) {
                throw ApiException.badRequest("INVALID_CHANGE", "A new activity needs a positive duration.", null);
            }
            durationMinutes = (int) Math.min(minutes, Integer.MAX_VALUE);
        }
        requireCity(trip.id, input.cityId);
        ProposalEntity proposal = new ProposalEntity();
        proposal.tripId = trip.id;
        proposal.author = membership.id;
        proposal.cityId = input.cityId;
        proposal.name = input.name.trim();
        proposal.category = category;
        proposal.location = location.trim();
        proposal.durationMin = durationMinutes;
        proposal.period = ProposalPeriod.ANY;
        if (input.period != null && !input.period.isBlank()) {
            proposal.period = period(input.period);
        }
        proposal.providerId = input.placeId;
        proposal.cover = input.coverId;
        proposal.description = input.description;
        proposal.link = input.link;
        proposal.latitude = input.latitude == null ? null : BigDecimal.valueOf(input.latitude);
        proposal.longitude = input.longitude == null ? null : BigDecimal.valueOf(input.longitude);
        proposal.openingHours = edu.cst3492.tripsync.shared.Hours.encode(input.hours);
        proposal.origin = "AGENT".equals(source) ? ProposalEntity.ORIGIN_AGENT : ProposalEntity.ORIGIN_MANUAL;
        proposal.createdAt = Times.now(clock);
        proposal.deleted = false;
        proposal.rev = 1;
        em.persist(proposal);
        em.flush();
        trip.proposalRev++;
        TripChangeEntity row = changeRow(trip, membership.userId, "ADD_PROPOSAL", "proposal:" + proposal.id,
                null, describe(proposal), source);
        em.persist(row);
        notices.notifyMembers(trip, membership.userId, NoticeService.PROPOSAL,
                "/trips/" + trip.id + "?proposal=" + proposal.id);
        return proposal;
    }

    /**
     * Models sometimes answer the period in prose or in Chinese ("上午", "morning"). Map the
     * common forms and fall back to ANY instead of rejecting a candidate that already passed
     * preview validation.
     */
    private static ProposalPeriod period(String raw) {
        String value = raw.trim().toUpperCase(java.util.Locale.ROOT);
        return switch (value) {
            case "MORNING", "上午", "早上", "早晨" -> ProposalPeriod.MORNING;
            case "NOON", "中午" -> ProposalPeriod.NOON;
            case "AFTERNOON", "下午" -> ProposalPeriod.AFTERNOON;
            case "EVENING", "傍晚", "晚上" -> ProposalPeriod.EVENING;
            case "NIGHT", "夜间", "夜晚" -> ProposalPeriod.NIGHT;
            default -> ProposalPeriod.ANY;
        };
    }

    private OccurrenceEntity requireItem(long tripId, Long itemId) {
        if (itemId == null) {
            throw ApiException.badRequest("INVALID_CHANGE", "The change is missing its item.", null);
        }
        OccurrenceEntity item = em.find(OccurrenceEntity.class, itemId);
        if (item == null || item.tripId == null || item.tripId.longValue() != tripId) {
            throw ApiException.notFound("ITEM_NOT_FOUND", "A candidate refers to a missing itinerary item.");
        }
        return item;
    }

    private TimePointResolver.Resolved resolve(Views.Point point, String field) {
        if (point == null || point.local == null || point.zone == null || point.place == null) {
            throw ApiException.badRequest("INVALID_CHANGE", "A change is missing an endpoint.", field);
        }
        return TimePointResolver.resolve(LocalDateTime.parse(point.local), point.zone, point.offset, field);
    }

    private void requireCity(long tripId, Long cityId) {
        if (cityId == null) {
            throw ApiException.badRequest("INVALID_CITY", "Provide the city of the endpoint.", "cityId");
        }
        List<DestinationEntity> found = em.createQuery("select d from DestinationEntity d where d.id = :id "
                        + "and d.tripId = :trip and d.retiredAt is null", DestinationEntity.class)
                .setParameter("id", cityId)
                .setParameter("trip", tripId)
                .getResultList();
        if (found.isEmpty()) {
            throw ApiException.notFound("CITY_NOT_FOUND", "The city is not part of this trip.");
        }
    }

    private void requireEditable(TripEntity trip) {
        if (trip.state != TripState.SCHEDULING && trip.state != TripState.ONGOING) {
            throw ApiException.conflict("STATE_NOT_ALLOWED",
                    "The itinerary cannot be edited in this state.", null, null);
        }
    }

    private Views.Itinerary itineraryView(TripEntity trip) {
        List<OccurrenceEntity> items = em.createQuery("select o from OccurrenceEntity o where o.tripId = :trip "
                        + "order by o.startUtc", OccurrenceEntity.class)
                .setParameter("trip", trip.id)
                .getResultList();
        return ItineraryViews.itinerary(trip, items);
    }

    private void recordChange(TripEntity trip, long accountId, String action, Long itemId,
                              String before, String after, String source) {
        TripChangeEntity change = changeRow(trip, accountId, action, "item:" + itemId, before, after, source);
        change.planRev = trip.planRev + 1;
        em.persist(change);
    }

    private TripChangeEntity changeRow(TripEntity trip, long accountId, String action, String target,
                                       String before, String after, String source) {
        TripChangeEntity change = new TripChangeEntity();
        change.tripId = trip.id;
        change.actor = accountId;
        change.action = action;
        change.target = target;
        change.source = source == null ? TripChangeEntity.SOURCE_MANUAL : source;
        change.beforeJson = before;
        change.afterJson = after;
        change.planRev = trip.planRev + 1;
        change.happenedAt = Times.now(clock);
        return change;
    }

    private String describe(OccurrenceEntity entity) {
        return JsonText.object(
                "proposalId", String.valueOf(entity.proposalId),
                "start", Times.localMinutes(entity.startLocal),
                "end", Times.localMinutes(entity.endLocal),
                "from", entity.fromPlace,
                "to", entity.toPlace);
    }

    private String describe(ProposalEntity entity) {
        return JsonText.object("name", entity.name, "category", entity.category == null ? null : entity.category.name(),
                "location", entity.location, "durationMinutes", String.valueOf(entity.durationMin));
    }

    // ------------------------------------------------------------------ shares

    @Transactional
    public List<PlanningViews.Snapshot> shares(long tripId, long accountId) {
        TripEntity trip = access.requireTrip(tripId);
        MembershipEntity membership = requireMember(trip, accountId);
        List<SharedPlanEntity> rows = em.createQuery("select s from SharedPlanEntity s, CandidateEntity c, "
                        + "MembershipEntity m where s.candidateId = c.id and c.owner = m.id "
                        + "and m.tripId = :trip and s.revokedAt is null order by s.sharedAt desc, s.id desc",
                        SharedPlanEntity.class)
                .setParameter("trip", trip.id)
                .getResultList();
        List<PlanningViews.Snapshot> views = new ArrayList<>();
        for (SharedPlanEntity row : rows) {
            views.add(snapshotView(row, trip));
        }
        return views;
    }

    @Transactional
    public PlanningViews.Snapshot share(long tripId, long accountId, long shareId) {
        TripEntity trip = access.requireTrip(tripId);
        requireMember(trip, accountId);
        return snapshotView(requireShare(tripId, shareId), trip);
    }

    public void revokeShare(long tripId, long accountId, long shareId) {
        guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            SharedPlanEntity share = requireShare(tripId, shareId);
            if (share.owner == null || share.owner.longValue() != membership.id) {
                throw ApiException.forbidden("SHARE_FORBIDDEN", "Only the author may revoke this share.");
            }
            if (share.revokedAt == null) {
                share.revokedAt = Times.now(clock);
            }
            return null;
        });
    }

    public PlanningViews.Candidate copyShare(long tripId, long accountId, long shareId,
                                             String key, String fingerprint) {
        return guard.inTrip(tripId, trip -> {
            MembershipEntity membership = requireMember(trip, accountId);
            SharedPlanEntity share = requireShare(tripId, shareId);
            String replay = idempotency.replay(accountId, "copyShare", key, fingerprint);
            if (replay != null) {
                return candidateView(em.find(CandidateEntity.class, Long.parseLong(replay)), trip);
            }
            CandidateEntity original = em.find(CandidateEntity.class, share.candidateId);
            CandidateEntity copy = new CandidateEntity();
            copy.owner = membership.id;
            copy.jobId = null;
            copy.state = CandidateEntity.READY;
            copy.source = original == null ? "AGENT" : original.source;
            copy.payload = share.snapshot;
            copy.dependencies = PlanCodec.dependenciesToJson(trip.planRev, trip.rosterRev, trip.ballotRev,
                    "FULL", null);
            copy.createdAt = Times.now(clock);
            em.persist(copy);
            em.flush();
            idempotency.record(accountId, "copyShare", key, fingerprint, String.valueOf(copy.id));
            return candidateView(copy, trip);
        });
    }

    private SharedPlanEntity requireShare(long tripId, long shareId) {
        SharedPlanEntity share = em.find(SharedPlanEntity.class, shareId);
        if (share == null || share.revokedAt != null) {
            throw ApiException.notFound("SHARE_NOT_FOUND", "The shared plan is not available.");
        }
        CandidateEntity candidate = em.find(CandidateEntity.class, share.candidateId);
        MembershipEntity owner = candidate == null || candidate.owner == null ? null
                : em.find(MembershipEntity.class, candidate.owner);
        if (owner == null || owner.tripId == null || owner.tripId.longValue() != tripId) {
            throw ApiException.notFound("SHARE_NOT_FOUND", "The shared plan is not available.");
        }
        return share;
    }

    private PlanningViews.Snapshot snapshotView(SharedPlanEntity share, TripEntity trip) {
        PlanningViews.Snapshot view = new PlanningViews.Snapshot();
        view.id = share.id;
        MembershipEntity owner = em.find(MembershipEntity.class, share.owner);
        view.author = owner == null ? null : members.view(owner, trip);
        CandidateEntity original = em.find(CandidateEntity.class, share.candidateId);
        long[] deps = original == null ? new long[]{0, 0, 0}
                : PlanCodec.dependenciesFromJson(original.dependencies);
        String impact = deps[0] == trip.planRev ? "VALID" : "OUTDATED";
        view.candidate = candidateView(share.candidateId, CandidateEntity.READY,
                original == null ? "AGENT" : original.source, share.snapshot, deps[0], impact);
        return view;
    }

    // ------------------------------------------------------------------ helpers

    private MembershipEntity requireMember(TripEntity trip, long accountId) {
        MembershipEntity membership = access.findActiveMembership(trip.id, accountId);
        if (membership == null) {
            throw ApiException.notFound("TRIP_NOT_FOUND", "The trip is not available.");
        }
        return membership;
    }
}
