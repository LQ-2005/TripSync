package edu.cst3492.tripsync.review;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Publication record with the warnings the organiser acknowledged at that moment.
 */
@Entity
@Table(name = "publication")
public class PublicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "trip_id")
    public Long tripId;

    @Column(name = "plan_rev")
    public long planRev;

    @Column(name = "actor")
    public Long actor;

    @Column(name = "warnings", columnDefinition = "json")
    public String warnings;

    @Column(name = "published_at")
    public LocalDateTime publishedAt;
}
