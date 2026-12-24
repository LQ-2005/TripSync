package edu.cst3492.tripsync.voting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Real name ballot. One row per proposal and member; withdrawing deletes the row.
 */
@Entity
@Table(name = "ballot")
public class BallotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "proposal_id")
    public Long proposalId;

    @Column(name = "member_id")
    public Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(name = "choice")
    public VoteChoice choice;

    @Column(name = "voted_at")
    public LocalDateTime votedAt;
}
