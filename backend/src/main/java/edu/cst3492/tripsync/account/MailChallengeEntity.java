package edu.cst3492.tripsync.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * One time verification code bound to a normalised email and a purpose. Only a digest is stored.
 * Re-issuing invalidates earlier codes for the same email and purpose; attempts are capped at five.
 */
@Entity
@Table(name = "mail_challenge")
public class MailChallengeEntity {

    public static final String PURPOSE_SIGNUP = "SIGNUP";
    public static final String PURPOSE_RESET = "RESET";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "email")
    public String email;

    @Column(name = "purpose")
    public String purpose;

    @Column(name = "digest")
    public String digest;

    @Column(name = "issued_at")
    public LocalDateTime issuedAt;

    @Column(name = "invalidated_at")
    public LocalDateTime invalidatedAt;

    @Column(name = "expires_at")
    public LocalDateTime expiresAt;

    @Column(name = "used_at")
    public LocalDateTime usedAt;

    @Column(name = "attempts")
    public int attempts;
}
