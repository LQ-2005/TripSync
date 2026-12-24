package edu.cst3492.tripsync.itinerary;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Append only change history. Conversations and prompts are never stored here; AI assisted changes
 * record the member who confirmed them.
 */
@Entity
@Table(name = "trip_change")
public class TripChangeEntity {

    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_AGENT = "AGENT";
    public static final String SOURCE_JAVA = "JAVA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "trip_id")
    public Long tripId;

    @Column(name = "actor")
    public Long actor;

    @Column(name = "action")
    public String action;

    @Column(name = "target")
    public String target;

    @Column(name = "source")
    public String source;

    @Column(name = "before_json", columnDefinition = "json")
    public String beforeJson;

    @Column(name = "after_json", columnDefinition = "json")
    public String afterJson;

    @Column(name = "plan_rev")
    public long planRev;

    @Column(name = "happened_at")
    public LocalDateTime happenedAt;
}
