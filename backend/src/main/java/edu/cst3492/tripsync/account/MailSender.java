package edu.cst3492.tripsync.account;

/**
 * Outgoing verification mail. A failed send never authorises anything: the account stays unverified
 * and the member may retry within the rate limit.
 */
public interface MailSender {

    void sendVerificationCode(String email, String purpose, String code);
}
