package edu.cst3492.tripsync.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Idempotency receipt for key marked commands. Unique per user, operation and key.
 */
@Entity
@Table(name = "request_receipt")
public class RequestReceiptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "user_id")
    public Long userId;

    @Column(name = "operation")
    public String operation;

    @Column(name = "key_value")
    public String keyValue;

    @Column(name = "fingerprint")
    public String fingerprint;

    @Column(name = "result_ref")
    public String resultRef;

    @Column(name = "created_at")
    public LocalDateTime createdAt;
}
