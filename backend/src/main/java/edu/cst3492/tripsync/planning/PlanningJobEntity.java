package edu.cst3492.tripsync.planning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Background planning job. One pending or running job per member is enforced by job_slot. */
@Entity
@Table(name = "planning_job")
public class PlanningJobEntity {

    public static final String PENDING = "PENDING";
    public static final String RUNNING = "RUNNING";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";
    public static final String CANCELLED = "CANCELLED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "member_id")
    public Long memberId;

    @Column(name = "state")
    public String state;

    @Column(name = "source")
    public String source;

    @Column(name = "step")
    public String step;

    @Column(name = "request_json", columnDefinition = "json")
    public String requestJson;

    @Column(name = "base_json", columnDefinition = "json")
    public String baseJson;

    @Column(name = "epoch")
    public long epoch;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(name = "finished_at")
    public LocalDateTime finishedAt;

    @Column(name = "failure")
    public String failure;
}
