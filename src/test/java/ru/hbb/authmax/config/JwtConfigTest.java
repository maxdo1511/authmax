package ru.hbb.authmax.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("JwtConfig Tests")
class JwtConfigTest {

    @Autowired
    private JwtConfig jwtConfig;

    @Test
    @DisplayName("Should load JWT configuration from properties")
    void shouldLoadJwtConfigurationFromProperties() {
        assertThat(jwtConfig.getAccessTtl()).isEqualTo(900);
        assertThat(jwtConfig.getRefreshTtl()).isEqualTo(2592000);
        assertThat(jwtConfig.getIssuer()).isEqualTo("auth-service-test");
        assertThat(jwtConfig.getSecret()).isNotNull();
        assertThat(jwtConfig.getSecret()).isNotEmpty();
    }

    @Test
    @DisplayName("Should convert access TTL to milliseconds")
    void shouldConvertAccessTtlToMilliseconds() {
        long expectedMillis = 900L * 1000;
        assertThat(jwtConfig.getAccessTtlMillis()).isEqualTo(expectedMillis);
    }

    @Test
    @DisplayName("Should convert refresh TTL to milliseconds")
    void shouldConvertRefreshTtlToMilliseconds() {
        long expectedMillis = 2592000L * 1000;
        assertThat(jwtConfig.getRefreshTtlMillis()).isEqualTo(expectedMillis);
    }
}
