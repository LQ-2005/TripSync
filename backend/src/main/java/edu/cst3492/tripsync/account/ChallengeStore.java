package edu.cst3492.tripsync.account;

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

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void recordFailure(long challengeId) {
        em.createQuery("update MailChallengeEntity c set c.attempts = c.attempts + 1 where c.id = :id")
                .setParameter("id", challengeId)
                .executeUpdate();
    }
}
