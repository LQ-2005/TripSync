package edu.cst3492.tripsync.shared;

import edu.cst3492.tripsync.account.RequestReceiptEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Idempotency support for operations marked K in the contract. The receipt is written inside the
 * caller's transaction, so a replay and the original write cannot both succeed.
 */
@ApplicationScoped
public class Idempotency {

    @PersistenceContext
    private EntityManager em;

    @Inject
    private Clock clock;

    /**
     * @return the stored result reference when the same request is replayed, otherwise {@code null}
     */
    public String replay(long userId, String operation, String key, String fingerprint) {
        requireKey(key);
        List<RequestReceiptEntity> found = em.createQuery(
                        "select r from RequestReceiptEntity r "
                                + "where r.userId = :user and r.operation = :operation and r.keyValue = :key",
                        RequestReceiptEntity.class)
                .setParameter("user", userId)
                .setParameter("operation", operation)
                .setParameter("key", key)
                .getResultList();
        if (found.isEmpty()) {
            return null;
        }
        RequestReceiptEntity receipt = found.get(0);
        if (!receipt.fingerprint.equals(fingerprint)) {
            throw ApiException.conflict("IDEMPOTENCY_CONFLICT",
                    "The key was already used with different parameters.", null, null);
        }
        return receipt.resultRef;
    }

    public void record(long userId, String operation, String key, String fingerprint, String resultRef) {
        requireKey(key);
        RequestReceiptEntity receipt = new RequestReceiptEntity();
        receipt.userId = userId;
        receipt.operation = operation;
        receipt.keyValue = key;
        receipt.fingerprint = fingerprint;
        receipt.resultRef = resultRef;
        receipt.createdAt = LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
        em.persist(receipt);
    }

    private void requireKey(String key) {
        if (key == null || key.isBlank()) {
            throw ApiException.badRequest("IDEMPOTENCY_KEY_REQUIRED",
                    "Provide an Idempotency-Key header.", "Idempotency-Key");
        }
    }
}
