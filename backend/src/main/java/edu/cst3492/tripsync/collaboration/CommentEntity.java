package edu.cst3492.tripsync.collaboration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Flat short comment on a proposal. Soft deleted so moderation keeps the row. */
@Entity
@Table(name = "activity_comment")
public class CommentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "proposal_id")
    public Long proposalId;

    /** Membership id of the author. */
    @Column(name = "author")
    public Long author;

    @Column(name = "body")
    public String body;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(name = "deleted")
    public boolean deleted;
}
