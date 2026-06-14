package ru.hbb.authmax.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("FeatureFlagConfig Tests")
class FeatureFlagConfigTest {

    @Autowired
    private FeatureFlagConfig featureFlagConfig;

    @Test
    @DisplayName("Should load feature flags from properties")
    void shouldLoadFeatureFlagsFromProperties() {
        assertThat(featureFlagConfig.isTwoFaEmail()).isTrue();
        assertThat(featureFlagConfig.isRequireEmailVerify()).isTrue();
        assertThat(featureFlagConfig.isAllowChangeEmail()).isTrue();
        assertThat(featureFlagConfig.isAllowChangePassword()).isTrue();
        assertThat(featureFlagConfig.isAllowChangeName()).isTrue();
    }
}
