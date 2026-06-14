package ru.hbb.authmax.service.outbox;

import ru.hbb.authmax.entity.OutboxEvent;

/**
 * Strategy for handling a single outbox event type. Implementations are registered as Spring
 * beans; the dispatcher routes events by {@link #eventType()}.
 */
public interface OutboxHandler {

    String eventType();

    void handle(OutboxEvent event) throws Exception;
}
