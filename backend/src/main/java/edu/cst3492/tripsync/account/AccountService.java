package edu.cst3492.tripsync.account;

import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Times;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Account lifecycle: verification codes, registration, password reset, sign in and profile.
 *
 * <p>Q4: a code is valid for 10 minutes, can be re-issued after 60 seconds, re-issuing invalidates
 * earlier codes for the same email and purpose, and a code dies after five failures or one use.
 */
@ApplicationScoped
public class AccountService {

    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;
    private static final int MIN_PASSWORD_LENGTH = 8;

    @PersistenceContext
    private EntityManager em;

    @Inject
    private PasswordHasher hasher;

    @Inject
    private MailSender mail;

    @Inject
    private ChallengeStore challenges;

    @Inject
    private Clock clock;

    private final SecureRandom random = new SecureRandom();

    public static String normalise(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public AccountEntity find(long accountId) {
        return em.find(AccountEntity.class, accountId);
    }

    public AccountEntity findByEmail(String rawEmail) {
        String email = normalise(rawEmail);
        if (email == null || email.isBlank()) {
            return null;
        }
        List<AccountEntity> found = em.createQuery("select a from AccountEntity a where a.email = :email",
                        AccountEntity.class)
                .setParameter("email", email)
                .getResultList();
        return found.isEmpty() ? null : found.get(0);
    }

    @Transactional
    public void issueCode(String rawEmail, String purpose) {
        String email = requireEmail(rawEmail);
        requirePurpose(purpose);
        LocalDateTime now = Times.now(clock);

        AccountEntity existing = findByEmail(email);
        if (MailChallengeEntity.PURPOSE_SIGNUP.equals(purpose) && existing != null) {
            throw ApiException.conflict("EMAIL_IN_USE", "This email is already registered.", null, null);
        }
        if (MailChallengeEntity.PURPOSE_RESET.equals(purpose) && existing == null) {
            // Do not disclose whether an account exists.
            return;
        }

        List<MailChallengeEntity> recent = em.createQuery(
                        "select c from MailChallengeEntity c where c.email = :email and c.purpose = :purpose "
                                + "order by c.issuedAt desc",
                        MailChallengeEntity.class)
                .setParameter("email", email)
                .setParameter("purpose", purpose)
                .setMaxResults(1)
                .getResultList();
        if (!recent.isEmpty() && recent.get(0).issuedAt.plus(RESEND_INTERVAL).isAfter(now)) {
            throw ApiException.tooManyRequests("CODE_RATE_LIMITED",
                    "Wait a minute before requesting another code.");
        }

        em.createQuery("update MailChallengeEntity c set c.invalidatedAt = :now "
                        + "where c.email = :email and c.purpose = :purpose "
                        + "and c.invalidatedAt is null and c.usedAt is null")
                .setParameter("now", now)
                .setParameter("email", email)
                .setParameter("purpose", purpose)
                .executeUpdate();

        String code = generateCode();
        MailChallengeEntity challenge = new MailChallengeEntity();
        challenge.email = email;
        challenge.purpose = purpose;
        challenge.digest = digest(email, purpose, code);
        challenge.issuedAt = now;
        challenge.expiresAt = now.plus(CODE_LIFETIME);
        challenge.attempts = 0;
        em.persist(challenge);
        em.flush();

        mail.sendVerificationCode(email, purpose, code);
    }

    @Transactional
    public AccountEntity register(String name, String rawEmail, String password, String confirmation, String code) {
        if (name == null || name.isBlank()) {
            throw ApiException.badRequest("INVALID_NAME", "Provide a display name.", "name");
        }
        String email = requireEmail(rawEmail);
        requirePassword(password, confirmation);
        if (findByEmail(email) != null) {
            throw ApiException.conflict("EMAIL_IN_USE", "This email is already registered.", null, null);
        }
        consumeCode(email, MailChallengeEntity.PURPOSE_SIGNUP, code);

        AccountEntity account = new AccountEntity();
        account.email = email;
        account.displayName = name.trim();
        account.passwordHash = hasher.hash(password);
        account.admin = false;
        account.disabled = false;
        account.registeredAt = Times.now(clock);
        account.rev = 1;
        em.persist(account);
        return account;
    }

    @Transactional
    public void resetPassword(String rawEmail, String password, String confirmation, String code) {
        String email = requireEmail(rawEmail);
        requirePassword(password, confirmation);
        AccountEntity account = findByEmail(email);
        if (account == null) {
            throw ApiException.unprocessable("CODE_INVALID", "The verification code is not valid.", "code");
        }
        consumeCode(email, MailChallengeEntity.PURPOSE_RESET, code);
        account.passwordHash = hasher.hash(password);
        account.rev++;
    }

    public AccountEntity authenticate(String rawEmail, String password) {
        AccountEntity account = findByEmail(rawEmail);
        if (account == null || password == null || !hasher.verify(password, account.passwordHash)) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "The email or password is incorrect.");
        }
        if (account.disabled) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "The account is disabled.");
        }
        return account;
    }

    @Transactional
    public AccountEntity updateProfile(long accountId, String name, Long avatarId, boolean clearAvatar) {
        AccountEntity account = em.find(AccountEntity.class, accountId);
        if (account == null) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Sign in to continue.");
        }
        if (name != null) {
            if (name.isBlank()) {
                throw ApiException.badRequest("INVALID_NAME", "Provide a display name.", "name");
            }
            account.displayName = name.trim();
        }
        if (clearAvatar) {
            account.avatar = null;
        } else if (avatarId != null) {
            account.avatar = avatarId;
        }
        account.rev++;
        return account;
    }

    @Transactional
    public void changePassword(long accountId, String current, String next, String confirmation) {
        AccountEntity account = em.find(AccountEntity.class, accountId);
        if (account == null) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Sign in to continue.");
        }
        if (current == null || !hasher.verify(current, account.passwordHash)) {
            throw ApiException.unprocessable("INVALID_CREDENTIALS", "The current password is incorrect.",
                    "currentPassword");
        }
        requirePassword(next, confirmation);
        account.passwordHash = hasher.hash(next);
        account.rev++;
    }

    private void consumeCode(String email, String purpose, String code) {
        if (code == null || code.isBlank()) {
            throw ApiException.badRequest("CODE_REQUIRED", "Provide the verification code.", "code");
        }
        List<MailChallengeEntity> found = em.createQuery(
                        "select c from MailChallengeEntity c where c.email = :email and c.purpose = :purpose "
                                + "and c.invalidatedAt is null and c.usedAt is null order by c.issuedAt desc",
                        MailChallengeEntity.class)
                .setParameter("email", email)
                .setParameter("purpose", purpose)
                .setMaxResults(1)
                .getResultList();
        if (found.isEmpty()) {
            throw ApiException.unprocessable("CODE_INVALID", "The verification code is not valid.", "code");
        }
        MailChallengeEntity challenge = found.get(0);
        LocalDateTime now = Times.now(clock);
        if (challenge.expiresAt.isBefore(now)) {
            throw ApiException.unprocessable("CODE_EXPIRED", "The verification code has expired.", "code");
        }
        if (challenge.attempts >= MAX_ATTEMPTS) {
            throw ApiException.unprocessable("CODE_EXHAUSTED", "The verification code can no longer be used.", "code");
        }
        if (!challenge.digest.equals(digest(email, purpose, code.trim()))) {
            challenges.recordFailure(challenge.id);
            throw ApiException.unprocessable("CODE_INVALID", "The verification code is not valid.", "code");
        }
        challenge.usedAt = now;
    }

    private String requireEmail(String rawEmail) {
        String email = normalise(rawEmail);
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw ApiException.badRequest("INVALID_EMAIL", "Provide an email address.", "email");
        }
        return email;
    }

    private void requirePurpose(String purpose) {
        if (!MailChallengeEntity.PURPOSE_SIGNUP.equals(purpose) && !MailChallengeEntity.PURPOSE_RESET.equals(purpose)) {
            throw ApiException.badRequest("INVALID_PURPOSE", "Provide SIGNUP or RESET.", "purpose");
        }
    }

    private void requirePassword(String password, String confirmation) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw ApiException.badRequest("INVALID_PASSWORD",
                    "The password must have at least " + MIN_PASSWORD_LENGTH + " characters.", "password");
        }
        if (!password.equals(confirmation)) {
            throw ApiException.badRequest("PASSWORD_MISMATCH", "The two passwords differ.", "confirmation");
        }
    }

    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
    }

    private String digest(String email, String purpose, String code) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest((email + "|" + purpose + "|" + code)
                    .getBytes(StandardCharsets.UTF_8)));
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 is not available", failure);
        }
    }
}
