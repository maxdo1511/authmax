package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddCookieOriginRequest {

    /** Web origin allowed to use cookie auth, e.g. {@code https://app.company.com}. */
    @NotBlank(message = "Origin is required")
    @Size(max = 255)
    private String origin;
}
