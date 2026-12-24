package edu.cst3492.tripsync.planning;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Message of a private planning thread. Old epochs stay until the thread is cleared. */
@Entity
@Table(name = "chat_message")
public class ChatMessageEntity {

    public static final String ROLE_USER = "USER";
    public static final String ROLE_ASSISTANT = "ASSISTANT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "thread_id")
    public Long threadId;

    @Column(name = "epoch")
    public long epoch;

    @Column(name = "role")
    public String role;

    @Column(name = "content")
    public String content;

    @Column(name = "created_at")
    public LocalDateTime createdAt;
}
