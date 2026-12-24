package edu.cst3492.tripsync.account;

import edu.cst3492.tripsync.shared.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.util.Optional;
import java.util.Properties;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * SMTP delivery through Jakarta Mail. Locally Mailpit receives the mail; a configurable relay is used
 * for real delivery. Credentials come from configuration and never from source.
 */
@ApplicationScoped
public class SmtpMailSender implements MailSender {

    @Inject
    @ConfigProperty(name = "tripsync.mail.host")
    Optional<String> host;

    @Inject
    @ConfigProperty(name = "tripsync.mail.port", defaultValue = "1025")
    int port;

    @Inject
    @ConfigProperty(name = "tripsync.mail.from", defaultValue = "no-reply@tripsync.local")
    String from;

    @Inject
    @ConfigProperty(name = "tripsync.mail.username")
    Optional<String> username;

    @Inject
    @ConfigProperty(name = "tripsync.mail.password")
    Optional<String> password;

    @Inject
    @ConfigProperty(name = "tripsync.mail.auth", defaultValue = "false")
    boolean auth;

    @Inject
    @ConfigProperty(name = "tripsync.mail.starttls", defaultValue = "false")
    boolean starttls;

    @Override
    public void sendVerificationCode(String email, String purpose, String code) {
        if (host.isEmpty() || host.get().isBlank()) {
            throw ApiException.unavailable("MAIL_UNAVAILABLE", "Mail delivery is not configured.");
        }
        Properties properties = new Properties();
        properties.put("mail.smtp.host", host.get());
        properties.put("mail.smtp.port", Integer.toString(port));
        properties.put("mail.smtp.auth", Boolean.toString(auth));
        properties.put("mail.smtp.starttls.enable", Boolean.toString(starttls));
        properties.put("mail.smtp.connectiontimeout", "5000");
        properties.put("mail.smtp.timeout", "5000");

        Session session;
        if (auth && username.isPresent() && !username.get().isBlank()) {
            session = Session.getInstance(properties, new jakarta.mail.Authenticator() {
                @Override
                protected jakarta.mail.PasswordAuthentication getPasswordAuthentication() {
                    return new jakarta.mail.PasswordAuthentication(username.get(), password.orElse(""));
                }
            });
        } else {
            session = Session.getInstance(properties);
        }

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(email, false));
            message.setSubject("TripSync verification code");
            message.setText("Your TripSync " + purpose.toLowerCase() + " code is " + code
                    + ". It is valid for 10 minutes and can be used once.");
            Transport.send(message);
        } catch (Exception failure) {
            throw ApiException.unavailable("MAIL_UNAVAILABLE", "The verification mail could not be sent.");
        }
    }
}
