package edu.cst3492.tripsync.collaboration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** In-app notification addressed to one account for one trip. Links are re-checked on access. */
@Entity
@Table(name = "notice")
public class NoticeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "recipient")
    public Long recipient;

    @Column(name = "trip_id")
    public Long tripId;

    @Column(name = "kind")
    public String kind;

    @Column(name = "target")
    public String target;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(name = "read_at")
    public LocalDateTime readAt;
}
