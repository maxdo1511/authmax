package ru.hbb.authmax.service.email;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.hbb.authmax.config.EmailConfig;
import ru.hbb.authmax.entity.OutboxEvent;
import ru.hbb.authmax.service.outbox.OutboxEventTypes;
import ru.hbb.authmax.service.outbox.OutboxHandler;

import java.util.Map;

/**
 * Outbox handlers responsible for turning queued email events into actual emails.
 * Each handler is bound to a specific {@link OutboxEventTypes} string.
 */
@Configuration
@RequiredArgsConstructor
public class EmailOutboxHandlers {

    private final EmailService emailService;
    private final EmailTemplateRenderer renderer;
    private final EmailConfig emailConfig;
    private final ObjectMapper objectMapper;

    @Bean
    public OutboxHandler emailVerificationHandler() {
        return new OutboxHandler() {
            @Override
            public String eventType() {
                return OutboxEventTypes.EMAIL_VERIFICATION_REQUESTED;
            }

            @Override
            public void handle(OutboxEvent event) throws Exception {
                Map<String, String> payload = parse(event);
                var rendered = renderer.render(emailConfig.getTemplates().getVerification(), payload);
                emailService.send(payload.get("email"), rendered.subject(), rendered.body());
            }
        };
    }

    @Bean
    public OutboxHandler passwordResetHandler() {
        return new OutboxHandler() {
            @Override
            public String eventType() {
                return OutboxEventTypes.PASSWORD_RESET_REQUESTED;
            }

            @Override
            public void handle(OutboxEvent event) throws Exception {
                Map<String, String> payload = parse(event);
                var rendered = renderer.render(emailConfig.getTemplates().getPasswordReset(), payload);
                emailService.send(payload.get("email"), rendered.subject(), rendered.body());
            }
        };
    }

    @Bean
    public OutboxHandler invitationHandler() {
        return new OutboxHandler() {
            @Override
            public String eventType() {
                return OutboxEventTypes.INVITATION_CREATED;
            }

            @Override
            public void handle(OutboxEvent event) throws Exception {
                Map<String, String> payload = parse(event);
                var rendered = renderer.render(emailConfig.getTemplates().getInvitation(), payload);
                emailService.send(payload.get("email"), rendered.subject(), rendered.body());
            }
        };
    }

    @Bean
    public OutboxHandler twoFactorHandler() {
        return new OutboxHandler() {
            @Override
            public String eventType() {
                return OutboxEventTypes.TWO_FACTOR_CODE_REQUESTED;
            }

            @Override
            public void handle(OutboxEvent event) throws Exception {
                Map<String, String> payload = parse(event);
                var rendered = renderer.render(emailConfig.getTemplates().getTwoFactor(), payload);
                emailService.send(payload.get("email"), rendered.subject(), rendered.body());
            }
        };
    }

    private Map<String, String> parse(OutboxEvent event) throws Exception {
        return objectMapper.readValue(event.getPayload(), new TypeReference<>() {
        });
    }
}
