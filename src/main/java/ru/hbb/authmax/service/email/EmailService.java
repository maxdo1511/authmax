package ru.hbb.authmax.service.email;

/**
 * Outbound email transport. Two implementations:
 * - {@link SmtpEmailService} when app.email.enabled=true and JavaMailSender is configured;
 * - {@link LoggingEmailService} fallback that just writes to the log (default for local/dev).
 */
public interface EmailService {

    void send(String to, String subject, String body);
}
