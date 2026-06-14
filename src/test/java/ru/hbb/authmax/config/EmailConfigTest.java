package ru.hbb.authmax.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("EmailConfig Tests")
class EmailConfigTest {

    @Autowired
    private EmailConfig emailConfig;

    @Test
    @DisplayName("Should load email configuration from properties")
    void shouldLoadEmailConfigurationFromProperties() {
        assertThat(emailConfig.getFromAddress()).isEqualTo("test@authmax.local");
        assertThat(emailConfig.getFromName()).isEqualTo("AuthMax Test");
        assertThat(emailConfig.isEnabled()).isFalse(); // Disabled for tests
    }
}
