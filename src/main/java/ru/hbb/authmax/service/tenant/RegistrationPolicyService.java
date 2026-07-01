package ru.hbb.authmax.service.tenant;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.hbb.authmax.entity.RegistrationMode;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.repository.TenantEmailDomainRepository;

/**
 * Read-only registration policy helpers shared by the password-registration flow
 * ({@code AuthenticationService}) and the OAuth provisioning flow ({@code OAuth2Service}).
 * Account-creation gating (whitelist / invite / disabled) is enforced here so both paths
 * stay consistent; login of existing members never consults this service.
 */
@Service
@RequiredArgsConstructor
public class RegistrationPolicyService {

    private final TenantEmailDomainRepository emailDomainRepository;

    /** Lower-cased domain part of an email, or {@code null} if malformed. */
    public String domainOf(String email) {
        if (email == null) {
            return null;
        }
        int at = email.lastIndexOf('@');
        if (at < 0 || at == email.length() - 1) {
            return null;
        }
        return email.substring(at + 1).toLowerCase();
    }

    /** True if the email's domain is in the tenant's allow-list. */
    public boolean matchesWhitelist(Tenant tenant, String email) {
        String domain = domainOf(email);
        return domain != null && emailDomainRepository.existsByTenantAndDomain(tenant, domain);
    }

    /**
     * Effective registration mode. The legacy {@code allowRegistration=false} flag is honoured as
     * {@link RegistrationMode#DISABLED} so older tenants keep working.
     */
    public RegistrationMode effectiveMode(Tenant tenant) {
        if (Boolean.FALSE.equals(tenant.getAllowRegistration())) {
            return RegistrationMode.DISABLED;
        }
        return tenant.getRegistrationMode() != null ? tenant.getRegistrationMode() : RegistrationMode.OPEN;
    }

    /** Whether a user not yet a member may be auto-attached to this tenant on authentication. */
    public boolean canAutoJoin(Tenant tenant, String email) {
        return Boolean.TRUE.equals(tenant.getAutoJoinByDomain()) && matchesWhitelist(tenant, email);
    }
}
