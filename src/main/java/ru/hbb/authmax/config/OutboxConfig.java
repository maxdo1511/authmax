package ru.hbb.authmax.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Outbox Pattern Configuration properties loaded from application.properties or env file.
 * Maps properties with prefix "app.outbox"
 */
@Configuration
@ConfigurationProperties(prefix = "app.outbox")
@Data
public class OutboxConfig {

    /**
     * Initial delay before first retry in milliseconds (default: 1000 = 1 second)
     */
    private long initialDelayMs = 1000;

    /**
     * Maximum number of retries (default: 10)
     */
    private int maxRetry = 10;

    /**
     * Backoff multiplier for exponential backoff (default: 2.0)
     */
    private double backoffMultiplier = 2.0;

    /**
     * Enable outbox dispatcher (default: true)
     * Set to false to disable background processing
     */
    private boolean dispatcherEnabled = true;

    /**
     * Dispatcher fixed rate in milliseconds (default: 5000 = 5 seconds)
     * How often to check for pending outbox events
     */
    private long dispatcherFixedRateMs = 5000;

    /**
     * Number of events processed per tick.
     */
    private int batchSize = 50;

    /**
     * Calculate retry delay with exponential backoff
     */
    public long calculateRetryDelay(int retryCount) {
        return (long) (initialDelayMs * Math.pow(backoffMultiplier, retryCount));
    }
}
