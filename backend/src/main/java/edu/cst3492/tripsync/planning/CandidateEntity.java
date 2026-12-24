package edu.cst3492.tripsync.planning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Saved planning candidate. Payload holds the changes, warnings and omitted items only. */
@Entity
@Table(name = "candidate")
public class CandidateEntity {

    public static final String READY = "READY";
    public static final String APPLIED = "APPLIED";
    public static final String OUTDATED = "OUTDATED";
    public static final String DISCARDED = "DISCARDED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    /** Membership id of the owner. */
    @Column(name = "owner")
    public Long owner;

    @Column(name = "job_id")
    public Long jobId;

    @Column(name = "state")
    public String state;

    @Column(name = "source")
    public String source;

    @Column(name = "payload", columnDefinition = "json")
    public String payload;

    @Column(name = "dependencies", columnDefinition = "json")
    public String dependencies;

    @Column(name = "created_at")
    public LocalDateTime createdAt;
}
