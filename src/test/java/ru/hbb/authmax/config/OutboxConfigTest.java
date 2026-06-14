package ru.hbb.authmax.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("OutboxConfig Tests")
class OutboxConfigTest {

    @Autowired
    private OutboxConfig outboxConfig;

    @Test
    @DisplayName("Should load outbox configuration from properties")
    void shouldLoadOutboxConfigurationFromProperties() {
        assertThat(outboxConfig.getInitialDelayMs()).isEqualTo(1000);
        assertThat(outboxConfig.getMaxRetry()).isEqualTo(3);
        assertThat(outboxConfig.getBackoffMultiplier()).isEqualTo(2.0);
        assertThat(outboxConfig.isDispatcherEnabled()).isFalse(); // Disabled for tests
    }

    @Test
    @DisplayName("Should calculate retry delay with exponential backoff")
    void shouldCalculateRetryDelayWithExponentialBackoff() {
        // Retry 0: 1000 * 2^0 = 1000
        assertThat(outboxConfig.calculateRetryDelay(0)).isEqualTo(1000);

        // Retry 1: 1000 * 2^1 = 2000
        assertThat(outboxConfig.calculateRetryDelay(1)).isEqualTo(2000);

        // Retry 2: 1000 * 2^2 = 4000
        assertThat(outboxConfig.calculateRetryDelay(2)).isEqualTo(4000);

        // Retry 3: 1000 * 2^3 = 8000
        assertThat(outboxConfig.calculateRetryDelay(3)).isEqualTo(8000);
    }
}
