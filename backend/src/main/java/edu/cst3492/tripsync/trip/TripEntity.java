package edu.cst3492.tripsync.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Trip with its main clock and the separated revision counters used for polling and optimistic
 * concurrency. The organiser is stored once and the role is derived from it.
 */
@Entity
@Table(name = "trip")
public class TripEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "creator")
    public Long creator;

    @Column(name = "organiser")
    public Long organiser;

    @Column(name = "title")
    public String title;

    @Column(name = "description")
    public String description;

    @Column(name = "cover")
    public Long cover;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode")
    public TripMode mode;

    @Column(name = "window_start")
    public LocalDate windowStart;

    @Column(name = "window_end")
    public LocalDate windowEnd;

    @Column(name = "days")
    public int days;

    @Column(name = "start_day")
    public LocalDate startDay;

    @Column(name = "end_day")
    public LocalDate endDay;

    @Column(name = "zone")
    public String zone;

    @Enumerated(EnumType.STRING)
    @Column(name = "state")
    public TripState state;

    @Column(name = "expired")
    public boolean expired;

    @Column(name = "suspended")
    public boolean suspended;

    @Column(name = "deleted")
    public boolean deleted;

    /** True once any other member has joined; such a trip can only be cancelled, never deleted. */
    @Column(name = "ever_shared")
    public boolean everShared;

    @Column(name = "rev")
    public long rev;

    @Column(name = "plan_rev")
    public long planRev;

    @Column(name = "roster_rev")
    public long rosterRev;

    @Column(name = "ballot_rev")
    public long ballotRev;

    @Column(name = "review_rev")
    public long reviewRev;

    @Column(name = "proposal_rev")
    public long proposalRev;

    @Column(name = "availability_rev")
    public long availabilityRev;

    @Column(name = "comment_rev")
    public long commentRev;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    public boolean hasDates() {
        return startDay != null && endDay != null;
    }
}
