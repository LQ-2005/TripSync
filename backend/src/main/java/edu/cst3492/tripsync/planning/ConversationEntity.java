package edu.cst3492.tripsync.planning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** One persistent private conversation per member and trip. Clearing bumps the epoch. */
@Entity
@Table(name = "conversation")
public class ConversationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "member_id")
    public Long memberId;

    @Column(name = "epoch")
    public long epoch;

    @Column(name = "updated_at")
    public LocalDateTime updatedAt;
}
