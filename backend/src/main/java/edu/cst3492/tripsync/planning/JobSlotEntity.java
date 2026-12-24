package edu.cst3492.tripsync.planning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Unique slot per member: at most one pending or running planning job per member. */
@Entity
@Table(name = "job_slot")
public class JobSlotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "member_id")
    public Long memberId;

    @Column(name = "job_id")
    public Long jobId;
}
