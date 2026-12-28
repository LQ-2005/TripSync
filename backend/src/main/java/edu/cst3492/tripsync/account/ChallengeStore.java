package edu.cst3492.tripsync.account;

import edu.cst3492.tripsync.shared.ApiException;
import java.time.LocalDateTime;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

/**
 * Failure counter for verification codes. It commits in its own transaction so that a rejected
 * attempt is still counted after the calling transaction rolls back.
 */
@ApplicationScoped
public class ChallengeStore {

    @PersistenceContext
    private EntityManager em;

    /** A single row per normalised address and purpose serialises simultaneous sends. */
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void reserveSend(String email, String purpose, LocalDateTime now) {
        em.createNativeQuery("INSERT INTO mail_send_slot (email, purpose) VALUES (?, ?) "
                        + "ON DUPLICATE KEY UPDATE reserved_at = reserved_at")
                .setParameter(1, email).setParameter(2, purpose).executeUpdate();
        int reserved = em.createNativeQuery("UPDATE mail_send_slot SET reserved_at = ? "
                        + "WHERE email = ? AND purpose = ? AND (reserved_at IS NULL OR reserved_at <= ?)")
                .setParameter(1, now).setParameter(2, email).setParameter(3, purpose)
                .setParameter(4, now.minusSeconds(60)).executeUpdate();
        if (reserved == 0) {
            throw ApiException.tooManyRequests("CODE_RATE_LIMITED",
                    "Wait a minute before requesting another code.");
        }
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void recordFailure(long challengeId) {
        em.createQuery("update MailChallengeEntity c set c.attempts = c.attempts + 1 where c.id = :id")
                .setParameter("id", challengeId)
                .executeUpdate();
    }
}
