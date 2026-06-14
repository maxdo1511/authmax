package ru.hbb.authmax.service.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Default EmailService when no real transport is configured: logs the message instead of
 * sending. Activated whenever no other {@link EmailService} bean is present, so the rest of
 * the application can always inject one.
 */
@Configuration
@Slf4j
public class LoggingEmailService {

    @Bean
    @ConditionalOnMissingBean(EmailService.class)
    public EmailService fallbackEmailService() {
        return (to, subject, body) ->
                log.info("[EMAIL FALLBACK] to={} subject={}\n{}", to, subject, body);
    }
}
