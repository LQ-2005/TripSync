package edu.cst3492.tripsync.trip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Ordered destination city. Retiring a city keeps the row for historical references and releases the
 * ordinal, so a retired destination is never part of the active order.
 */
@Entity
@Table(name = "destination")
public class DestinationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "trip_id")
    public Long tripId;

    @Column(name = "ordinal")
    public Integer ordinal;

    @Column(name = "retired_at")
    public LocalDateTime retiredAt;

    @Column(name = "name")
    public String name;

    @Column(name = "zone")
    public String zone;
}
