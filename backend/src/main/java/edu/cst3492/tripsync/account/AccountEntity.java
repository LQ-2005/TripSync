package edu.cst3492.tripsync.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Account identity. The email is stored normalised; no plaintext password or code is ever stored.
 * Timestamps are UTC instants.
 */
@Entity
@Table(name = "account")
public class AccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "email")
    public String email;

    @Column(name = "display_name")
    public String displayName;

    @Column(name = "password_hash")
    public String passwordHash;

    @Column(name = "admin")
    public boolean admin;

    @Column(name = "disabled")
    public boolean disabled;

    @Column(name = "registered_at")
    public LocalDateTime registeredAt;

    @Column(name = "avatar")
    public Long avatar;

    @Column(name = "rev")
    public long rev;
}
