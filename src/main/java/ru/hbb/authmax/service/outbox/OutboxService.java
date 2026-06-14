package ru.hbb.authmax.service.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.OutboxConfig;
import ru.hbb.authmax.entity.OutboxEvent;
import ru.hbb.authmax.repository.OutboxEventRepository;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxService {

    private final OutboxEventRepository outboxRepository;
    private final OutboxConfig outboxConfig;
    private final ObjectMapper objectMapper;

    /**
     * Persist an event in the same transaction as the calling business logic.
     */
    @Transactional
    public OutboxEvent publish(String aggregateType, String aggregateId,
                               String eventType, Map<String, Object> payload) {
        try {
            OutboxEvent event = OutboxEvent.builder()
                    .aggregateType(aggregateType)
                    .aggregateId(aggregateId)
                    .eventType(eventType)
                    .payload(objectMapper.writeValueAsString(payload))
                    .status(OutboxEvent.Status.PENDING)
                    .retryCount(0)
                    .maxRetry(outboxConfig.getMaxRetry())
                    .build();
            OutboxEvent saved = outboxRepository.save(event);
            log.debug("Outbox event published id={} type={}", saved.getId(), eventType);
            return saved;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }

    public <T> T readPayload(OutboxEvent event, Class<T> type) {
        try {
            return objectMapper.readValue(event.getPayload(), type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Malformed outbox payload for id=" + event.getId(), e);
        }
    }
}
