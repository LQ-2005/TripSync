package edu.cst3492.tripsync.availability;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Submitted per day answer of one member. One row per member and day.
 */
@Entity
@Table(name = "availability")
public class AvailabilityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "member_id")
    public Long memberId;

    @Column(name = "day")
    public LocalDate day;

    @Enumerated(EnumType.STRING)
    @Column(name = "answer")
    public AnswerStatus answer;

    @Column(name = "submitted_at")
    public LocalDateTime submittedAt;
}
