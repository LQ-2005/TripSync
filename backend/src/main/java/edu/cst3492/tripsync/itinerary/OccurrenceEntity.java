package edu.cst3492.tripsync.itinerary;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * One scheduled item. Each row keeps its own date, times and notes while sharing the proposal and its
 * votes. Transport endpoints store the local wall time, the region zone and the resolved UTC instant.
 */
@Entity
@Table(name = "occurrence")
public class OccurrenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "trip_id")
    public Long tripId;

    @Column(name = "proposal_id")
    public Long proposalId;

    @Column(name = "from_city")
    public Long fromCity;

    @Column(name = "to_city")
    public Long toCity;

    @Column(name = "from_place")
    public String fromPlace;

    @Column(name = "to_place")
    public String toPlace;

    @Column(name = "start_local")
    public LocalDateTime startLocal;

    @Column(name = "end_local")
    public LocalDateTime endLocal;

    @Column(name = "start_zone")
    public String startZone;

    @Column(name = "end_zone")
    public String endZone;

    @Column(name = "start_utc")
    public LocalDateTime startUtc;

    @Column(name = "end_utc")
    public LocalDateTime endUtc;

    @Column(name = "notes")
    public String notes;

    @Column(name = "rev")
    public long rev;
}
