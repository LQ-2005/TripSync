package edu.cst3492.tripsync.proposal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Reusable activity proposal. One proposal may back several itinerary items; votes belong to the
 * proposal. Facts that the place service did not confirm stay empty.
 */
@Entity
@Table(name = "proposal")
public class ProposalEntity {

    public static final String ORIGIN_MANUAL = "MANUAL";
    public static final String ORIGIN_AGENT = "AGENT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "trip_id")
    public Long tripId;

    /** Membership id of the author. */
    @Column(name = "author")
    public Long author;

    @Column(name = "city_id")
    public Long cityId;

    @Column(name = "name")
    public String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "category")
    public ProposalCategory category;

    @Column(name = "location")
    public String location;

    @Column(name = "provider_id")
    public String providerId;

    @Column(name = "latitude")
    public BigDecimal latitude;

    @Column(name = "longitude")
    public BigDecimal longitude;

    @Column(name = "cover")
    public Long cover;

    @Column(name = "description")
    public String description;

    @Column(name = "link")
    public String link;

    /** JSON array of weekday opening hours reported by the place service; null when unknown. */
    @Column(name = "opening_hours")
    public String openingHours;

    @Column(name = "duration_min")
    public int durationMin;

    @Enumerated(EnumType.STRING)
    @Column(name = "period")
    public ProposalPeriod period;

    @Column(name = "origin")
    public String origin;

    @Column(name = "created_at")
    public LocalDateTime createdAt;

    @Column(name = "deleted")
    public boolean deleted;

    @Column(name = "rev")
    public long rev;
}
