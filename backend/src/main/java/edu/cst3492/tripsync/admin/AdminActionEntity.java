package edu.cst3492.tripsync.admin;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Audit row for significant administrator actions. Never stores private trip content. */
@Entity
@Table(name = "admin_action")
public class AdminActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "actor")
    public Long actor;

    @Column(name = "action")
    public String action;

    @Column(name = "subject")
    public String subject;

    @Column(name = "reason")
    public String reason;

    @Column(name = "happened_at")
    public LocalDateTime happenedAt;
}
