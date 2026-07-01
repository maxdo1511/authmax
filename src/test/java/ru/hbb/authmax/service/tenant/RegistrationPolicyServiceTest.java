package ru.hbb.authmax.service.tenant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.hbb.authmax.entity.RegistrationMode;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.repository.TenantEmailDomainRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RegistrationPolicyService Tests")
class RegistrationPolicyServiceTest {

    @Mock
    private TenantEmailDomainRepository emailDomainRepository;

    @InjectMocks
    private RegistrationPolicyService service;

    private Tenant tenant() {
        return Tenant.builder().id(1L).tenantKey("acme").build();
    }

    @Test
    @DisplayName("domainOf extracts and lower-cases the domain part")
    void domainOf() {
        assertThat(service.domainOf("User@Company.COM")).isEqualTo("company.com");
        assertThat(service.domainOf("a@b@company.com")).isEqualTo("company.com");
    }

    @Test
    @DisplayName("domainOf returns null for malformed emails")
    void domainOfMalformed() {
        assertThat(service.domainOf(null)).isNull();
        assertThat(service.domainOf("no-at-sign")).isNull();
        assertThat(service.domainOf("trailing@")).isNull();
    }

    @Test
    @DisplayName("matchesWhitelist consults the repository with the normalized domain")
    void matchesWhitelist() {
        Tenant t = tenant();
        when(emailDomainRepository.existsByTenantAndDomain(t, "company.com")).thenReturn(true);
        assertThat(service.matchesWhitelist(t, "alice@Company.com")).isTrue();
        assertThat(service.matchesWhitelist(t, "bob@other.com")).isFalse();
    }

    @Test
    @DisplayName("matchesWhitelist is false for malformed email without hitting the repo")
    void matchesWhitelistMalformed() {
        assertThat(service.matchesWhitelist(tenant(), "garbage")).isFalse();
    }

    @Test
    @DisplayName("effectiveMode: legacy allowRegistration=false maps to DISABLED")
    void effectiveModeLegacyDisabled() {
        Tenant t = Tenant.builder().allowRegistration(false).registrationMode(RegistrationMode.OPEN).build();
        assertThat(service.effectiveMode(t)).isEqualTo(RegistrationMode.DISABLED);
    }

    @Test
    @DisplayName("effectiveMode: registration_mode wins when registration is allowed")
    void effectiveModeUsesMode() {
        Tenant t = Tenant.builder().allowRegistration(true).registrationMode(RegistrationMode.INVITE_ONLY).build();
        assertThat(service.effectiveMode(t)).isEqualTo(RegistrationMode.INVITE_ONLY);
    }

    @Test
    @DisplayName("effectiveMode defaults to OPEN when mode is null")
    void effectiveModeDefault() {
        Tenant t = Tenant.builder().allowRegistration(true).registrationMode(null).build();
        assertThat(service.effectiveMode(t)).isEqualTo(RegistrationMode.OPEN);
    }

    @Test
    @DisplayName("canAutoJoin requires both the flag and a whitelist match")
    void canAutoJoin() {
        Tenant withFlag = Tenant.builder().id(1L).autoJoinByDomain(true).build();
        when(emailDomainRepository.existsByTenantAndDomain(withFlag, "company.com")).thenReturn(true);
        assertThat(service.canAutoJoin(withFlag, "x@company.com")).isTrue();

        Tenant noFlag = Tenant.builder().id(2L).autoJoinByDomain(false).build();
        assertThat(service.canAutoJoin(noFlag, "x@company.com")).isFalse();
    }
}
