package edu.cst3492.tripsync.membership;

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
 * Membership of one account in one trip. Left and removed records are kept for history and re-entry
 * restrictions; blocked members need an explicit unblock before they can rejoin.
 */
@Entity
@Table(name = "membership")
public class MembershipEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "trip_id")
    public Long tripId;

    @Column(name = "user_id")
    public Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    public MembershipStatus status;

    @Column(name = "joined_at")
    public LocalDateTime joinedAt;

    @Column(name = "left_at")
    public LocalDateTime leftAt;

    @Column(name = "blocked")
    public boolean blocked;
}
