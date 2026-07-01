package ru.hbb.authmax.service.tenant;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.hbb.authmax.config.EmailConfig;
import ru.hbb.authmax.config.InvitationProperties;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.TenantInvitation;
import ru.hbb.authmax.entity.UserRole;
import ru.hbb.authmax.exception.AuthmaxException;
import ru.hbb.authmax.repository.TenantInvitationRepository;
import ru.hbb.authmax.service.outbox.OutboxEventTypes;
import ru.hbb.authmax.service.outbox.OutboxService;
import ru.hbb.authmax.util.TokenGenerator;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Lifecycle of tenant invitations: issue (with email), validate at registration, accept, list,
 * revoke. Used to gate registration when a tenant is {@code INVITE_ONLY}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InvitationService {

    private final TenantInvitationRepository invitationRepository;
    private final InvitationProperties invitationProperties;
    private final OutboxService outboxService;
    private final EmailConfig emailConfig;

    @Transactional
    public TenantInvitation create(Tenant tenant, String email, UserRole role, String invitedBy) {
        String normalizedEmail = email.trim().toLowerCase();
        UserRole effectiveRole = role != null ? role : UserRole.USER;

        String token = TokenGenerator.urlSafe(invitationProperties.getTokenBytes());
        TenantInvitation invitation = TenantInvitation.builder()
                .tenant(tenant)
                .email(normalizedEmail)
                .role(effectiveRole)
                .token(token)
                .status(TenantInvitation.Status.PENDING)
                .invitedBy(invitedBy)
                .expiresAt(LocalDateTime.now().plusHours(invitationProperties.getTtlHours()))
                .build();
        invitation = invitationRepository.save(invitation);

        outboxService.publish("TENANT_INVITATION", invitation.getId().toString(),
                OutboxEventTypes.INVITATION_CREATED,
                Map.of(
                        "email", normalizedEmail,
                        "tenant_name", tenant.getName(),
                        "tenant_key", tenant.getTenantKey(),
                        "token", token,
                        "base_url", emailConfig.getBaseUrl(),
                        "ttl_hours", String.valueOf(invitationProperties.getTtlHours())
                ));
        log.info("Invitation created tenant={} email={} role={}", tenant.getTenantKey(), normalizedEmail, effectiveRole);
        return invitation;
    }

    /**
     * Validate an invite token presented at registration. Throws if it's missing, unknown, for a
     * different tenant/email, or expired/used.
     */
    @Transactional(readOnly = true)
    public TenantInvitation requireValid(Tenant tenant, String email, String token) {
        if (token == null || token.isBlank()) {
            throw new AuthmaxException("An invitation is required to register for this tenant",
                    "INVITE_REQUIRED", HttpStatus.FORBIDDEN);
        }
        TenantInvitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new AuthmaxException("Invitation is invalid",
                        "INVALID_INVITE", HttpStatus.FORBIDDEN));
        boolean sameTenant = invitation.getTenant().getId().equals(tenant.getId());
        boolean sameEmail = invitation.getEmail().equalsIgnoreCase(email);
        if (!sameTenant || !sameEmail || !invitation.isUsable()) {
            throw new AuthmaxException("Invitation is invalid, expired or already used",
                    "INVALID_INVITE", HttpStatus.FORBIDDEN);
        }
        return invitation;
    }

    /** Pending invitation for an email (used by OAuth provisioning under INVITE_ONLY), or null. */
    @Transactional(readOnly = true)
    public TenantInvitation findPending(Tenant tenant, String email) {
        if (email == null) {
            return null;
        }
        return invitationRepository
                .findFirstByTenantAndEmailAndStatus(tenant, email.toLowerCase(), TenantInvitation.Status.PENDING)
                .filter(TenantInvitation::isUsable)
                .orElse(null);
    }

    @Transactional
    public void accept(TenantInvitation invitation) {
        invitation.accept();
        invitationRepository.save(invitation);
    }

    @Transactional(readOnly = true)
    public List<TenantInvitation> list(Tenant tenant) {
        return invitationRepository.findByTenant(tenant);
    }

    @Transactional
    public void revoke(Tenant tenant, Long invitationId) {
        TenantInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new AuthmaxException("Invitation not found",
                        "INVITE_NOT_FOUND", HttpStatus.NOT_FOUND));
        if (!invitation.getTenant().getId().equals(tenant.getId())) {
            throw new AuthmaxException("Invitation belongs to another tenant",
                    "INVITE_NOT_FOUND", HttpStatus.NOT_FOUND);
        }
        invitation.setStatus(TenantInvitation.Status.REVOKED);
        invitationRepository.save(invitation);
    }
}
