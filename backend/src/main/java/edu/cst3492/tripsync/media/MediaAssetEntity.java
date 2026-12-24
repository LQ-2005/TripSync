package edu.cst3492.tripsync.media;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** Uploaded image metadata. Bytes live under the configured media directory, never in the database. */
@Entity
@Table(name = "media_asset")
public class MediaAssetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    public Long id;

    @Column(name = "owner")
    public Long owner;

    @Column(name = "object_key")
    public String objectKey;

    @Column(name = "mime")
    public String mime;

    @Column(name = "size_bytes")
    public long sizeBytes;

    @Column(name = "created_at")
    public LocalDateTime createdAt;
}
