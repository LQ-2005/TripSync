package edu.cst3492.tripsync.media;

import edu.cst3492.tripsync.account.AccountEntity;
import edu.cst3492.tripsync.membership.MembershipStatus;
import edu.cst3492.tripsync.shared.AccessGuard;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Times;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.util.UUID;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * M01/M05/M11 image storage for avatars, trip covers and proposal covers.
 *
 * <p>Only PNG, JPEG, GIF and WebP up to 5 MiB are accepted; the type is detected from the content,
 * never from the request header. Files are stored under {@code tripsync.media.dir} with random keys.
 */
@ApplicationScoped
public class MediaService {

    public static final int MAX_BYTES = 5 * 1024 * 1024;

    @PersistenceContext
    private EntityManager em;

    @Inject
    private AccessGuard access;

    @Inject
    private Clock clock;

    @Inject
    @ConfigProperty(name = "tripsync.media.dir", defaultValue = "tripsync-media")
    String mediaDir;

    @Transactional
    public long store(long accountId, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw ApiException.unprocessable("IMAGE_REQUIRED", "Upload an image file.", "file");
        }
        if (bytes.length > MAX_BYTES) {
            throw ApiException.unprocessable("IMAGE_TOO_LARGE", "Images may be at most 5 MiB.", "file");
        }
        String mime = detect(bytes);
        if (mime == null) {
            throw ApiException.unprocessable("IMAGE_TYPE_UNSUPPORTED",
                    "Upload a PNG, JPEG, GIF or WebP image.", "file");
        }
        String key = UUID.randomUUID().toString().replace("-", "") + extension(mime);
        Path target = directory().resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException failure) {
            throw ApiException.unavailable("MEDIA_UNAVAILABLE", "The image could not be stored.");
        }
        MediaAssetEntity entity = new MediaAssetEntity();
        entity.owner = accountId;
        entity.objectKey = key;
        entity.mime = mime;
        entity.sizeBytes = bytes.length;
        entity.createdAt = Times.now(clock);
        em.persist(entity);
        em.flush();
        return entity.id;
    }

    public record Asset(byte[] bytes, String mime) {
    }

    public Asset load(long assetId) {
        AccountEntity viewer = access.requireAccount();
        MediaAssetEntity entity = em.find(MediaAssetEntity.class, assetId);
        if (entity == null) {
            throw ApiException.notFound("MEDIA_NOT_FOUND", "The image is not available.");
        }
        boolean owner = entity.owner != null && entity.owner.longValue() == viewer.id;
        if (!owner && !visibleTo(viewer.id, assetId)) {
            // Non-members must not learn that the asset exists (AC-54).
            throw ApiException.notFound("MEDIA_NOT_FOUND", "The image is not available.");
        }
        Path path = directory().resolve(entity.objectKey);
        try {
            return new Asset(Files.readAllBytes(path), entity.mime);
        } catch (IOException failure) {
            throw ApiException.notFound("MEDIA_NOT_FOUND", "The image is not available.");
        }
    }

    /**
     * A cover or avatar is visible to the owner and to active members of a trip that uses it.
     * Removed members lose access once no shared trip still references the image.
     */
    private boolean visibleTo(long viewerId, long assetId) {
        long asAvatar = em.createQuery("select count(a) from AccountEntity a, MembershipEntity mine, "
                        + "MembershipEntity theirs where a.avatar = :asset and mine.userId = :viewer "
                        + "and theirs.userId = a.id and mine.tripId = theirs.tripId "
                        + "and mine.status = :active and theirs.status = :active", Long.class)
                .setParameter("asset", assetId)
                .setParameter("viewer", viewerId)
                .setParameter("active", MembershipStatus.ACTIVE)
                .getSingleResult();
        if (asAvatar > 0) {
            return true;
        }
        long asCover = em.createQuery("select count(t) from TripEntity t, MembershipEntity mine "
                        + "where t.cover = :asset and t.deleted = false and mine.tripId = t.id "
                        + "and mine.userId = :viewer and mine.status = :active", Long.class)
                .setParameter("asset", assetId)
                .setParameter("viewer", viewerId)
                .setParameter("active", MembershipStatus.ACTIVE)
                .getSingleResult();
        if (asCover > 0) {
            return true;
        }
        long asProposalCover = em.createQuery("select count(p) from ProposalEntity p, MembershipEntity mine "
                        + "where p.cover = :asset and p.deleted = false and mine.tripId = p.tripId "
                        + "and mine.userId = :viewer and mine.status = :active", Long.class)
                .setParameter("asset", assetId)
                .setParameter("viewer", viewerId)
                .setParameter("active", MembershipStatus.ACTIVE)
                .getSingleResult();
        return asProposalCover > 0;
    }

    /** Ensures the asset exists and belongs to the account, e.g. before setting it as an avatar. */
    public void requireOwned(long accountId, Long assetId) {
        if (assetId == null) {
            return;
        }
        MediaAssetEntity entity = em.find(MediaAssetEntity.class, assetId);
        if (entity == null || entity.owner == null || entity.owner.longValue() != accountId) {
            throw ApiException.unprocessable("MEDIA_NOT_FOUND", "Upload the image first.", "coverId");
        }
    }

    private Path directory() {
        Path path = Paths.get(mediaDir);
        if (!path.isAbsolute()) {
            path = Paths.get(System.getProperty("java.io.tmpdir")).resolve(mediaDir);
        }
        return path;
    }

    private String detect(byte[] b) {
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47) {
            return "image/png";
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') {
            return "image/gif";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private String extension(String mime) {
        return switch (mime) {
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case "image/gif" -> ".gif";
            default -> ".webp";
        };
    }
}
