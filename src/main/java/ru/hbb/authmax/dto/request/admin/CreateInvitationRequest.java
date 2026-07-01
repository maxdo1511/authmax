package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import ru.hbb.authmax.entity.UserRole;

@Data
public class CreateInvitationRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Size(max = 255)
    private String email;

    /** Role granted on acceptance. Defaults to USER when omitted. */
    private UserRole role;
}
