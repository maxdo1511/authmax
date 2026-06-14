package ru.hbb.authmax.service.outbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.OutboxConfig;
import ru.hbb.authmax.entity.OutboxEvent;
import ru.hbb.authmax.repository.OutboxEventRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@ConditionalOnProperty(prefix = "app.outbox", name = "dispatcher-enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class OutboxDispatcher {

    private final OutboxEventRepository outboxRepository;
    private final OutboxConfig outboxConfig;
    private final List<OutboxHandler> handlers;

    private Map<String, OutboxHandler> handlersByType;

    @Scheduled(fixedDelayString = "${app.outbox.dispatcher-fixed-rate-ms:5000}")
    @Transactional
    public void tick() {
        if (handlersByType == null) {
            handlersByType = handlers.stream()
                    .collect(Collectors.toMap(OutboxHandler::eventType, Function.identity(),
                            (a, b) -> a));
        }
        List<OutboxEvent> ready = outboxRepository.findReadyForDispatch(
                LocalDateTime.now(), PageRequest.of(0, outboxConfig.getBatchSize()));
        for (OutboxEvent event : ready) {
            process(event);
        }
    }

    private void process(OutboxEvent event) {
        OutboxHandler handler = handlersByType.get(event.getEventType());
        if (handler == null) {
            log.warn("No handler registered for outbox event type={}", event.getEventType());
            event.markFailed("no_handler", null);
            outboxRepository.save(event);
            return;
        }
        try {
            event.setStatus(OutboxEvent.Status.PROCESSING);
            outboxRepository.save(event);

            handler.handle(event);

            event.markCompleted();
            outboxRepository.save(event);
        } catch (Exception e) {
            long delay = outboxConfig.calculateRetryDelay(event.getRetryCount());
            event.markFailed(e.getMessage(), LocalDateTime.now().plusNanos(delay * 1_000_000L));
            outboxRepository.save(event);
            log.error("Outbox event id={} failed: {} (retry {}/{})",
                    event.getId(), e.getMessage(), event.getRetryCount(), event.getMaxRetry());
        }
    }
}
