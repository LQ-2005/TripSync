package edu.cst3492.tripsync.membership;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Reusable invitation for one trip. Only a digest is stored; rotating replaces the row so earlier
 * codes and links stop working immediately.
 */
@Entity
@Table(name = "invitation")
public class InvitationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "trip_id")
    public Long tripId;

    @Column(name = "digest")
    public String digest;

    @Column(name = "issued_at")
    public LocalDateTime issuedAt;
}
