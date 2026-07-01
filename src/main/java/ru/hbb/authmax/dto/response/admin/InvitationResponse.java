package ru.hbb.authmax.dto.response.admin;

import lombok.Builder;
import lombok.Data;
import ru.hbb.authmax.entity.TenantInvitation;

import java.time.LocalDateTime;

@Data
@Builder
public class InvitationResponse {
    private Long id;
    private String email;
    private String role;
    private String status;
    /** Present only in the create response so the admin can share the link; never in listings. */
    private String token;
    private String invitedBy;
    private LocalDateTime expiresAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime createdAt;

    /** Listing view — token withheld. */
    public static InvitationResponse from(TenantInvitation i) {
        return base(i).build();
    }

    /** Create view — includes the one-time token. */
    public static InvitationResponse ofIssued(TenantInvitation i) {
        return base(i).token(i.getToken()).build();
    }

    private static InvitationResponseBuilder base(TenantInvitation i) {
        return InvitationResponse.builder()
                .id(i.getId())
                .email(i.getEmail())
                .role(i.getRole().name())
                .status(i.getStatus().name())
                .invitedBy(i.getInvitedBy())
                .expiresAt(i.getExpiresAt())
                .acceptedAt(i.getAcceptedAt())
                .createdAt(i.getCreatedAt());
    }
}
