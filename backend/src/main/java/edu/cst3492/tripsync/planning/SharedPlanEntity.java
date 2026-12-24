package edu.cst3492.tripsync.planning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Sanitised fixed snapshot shared with current members. Revoking hides it but keeps copies. */
@Entity
@Table(name = "shared_plan")
public class SharedPlanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "candidate_id")
    public Long candidateId;

    /** Membership id of the author. */
    @Column(name = "owner")
    public Long owner;

    @Column(name = "snapshot", columnDefinition = "json")
    public String snapshot;

    @Column(name = "shared_at")
    public LocalDateTime sharedAt;

    @Column(name = "revoked_at")
    public LocalDateTime revokedAt;
}
