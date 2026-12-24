package edu.cst3492.tripsync.review;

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
 * Member opinion on one plan revision. Substantive changes and reopening bump plan_rev, so earlier
 * opinions stay as history.
 */
@Entity
@Table(name = "feedback")
public class FeedbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "member_id")
    public Long memberId;

    @Column(name = "plan_rev")
    public long planRev;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision")
    public FeedbackDecision decision;

    @Column(name = "message")
    public String message;

    @Column(name = "written_at")
    public LocalDateTime writtenAt;
}
