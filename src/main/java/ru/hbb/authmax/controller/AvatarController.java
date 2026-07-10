package ru.hbb.authmax.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.hbb.authmax.dto.response.common.ApiResponse;
import ru.hbb.authmax.dto.response.user.AvatarResponse;
import ru.hbb.authmax.exception.UnsupportedAvatarFormatException;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.service.avatar.AvatarService;

import java.io.IOException;

/**
 * CRUD for the authenticated user's (global) profile avatar. Each mutating call is gated by the
 * current tenant having the avatar feature enabled (checked inside {@link AvatarService}). The
 * tenant is read from the authenticated principal, mirroring {@code UserController#changeEmail}.
 */
@RestController
@RequestMapping("/api/v1/user/avatar")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER') or hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
public class AvatarController {

    private final AvatarService avatarService;

    @PostMapping
    public ResponseEntity<ApiResponse<AvatarResponse>> upload(
            @AuthenticationPrincipal AuthmaxPrincipal principal,
            @RequestParam("file") MultipartFile file) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UnsupportedAvatarFormatException("Unable to read uploaded file");
        }
        AvatarService.AvatarView view = avatarService.upload(
                principal.getTenantKey(), principal.getSubject(), bytes, file.getSize());
        return ResponseEntity.ok(ApiResponse.success(AvatarResponse.from(view)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<AvatarResponse>> get(
            @AuthenticationPrincipal AuthmaxPrincipal principal) {
        AvatarService.AvatarView view = avatarService.current(
                principal.getTenantKey(), principal.getSubject());
        return ResponseEntity.ok(ApiResponse.success(AvatarResponse.from(view)));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal AuthmaxPrincipal principal) {
        avatarService.delete(principal.getTenantKey(), principal.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Avatar removed"));
    }
}
