package ru.hbb.authmax.dto.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddEmailDomainRequest {

    @NotBlank(message = "Domain is required")
    @Size(max = 255)
    private String domain;
}
