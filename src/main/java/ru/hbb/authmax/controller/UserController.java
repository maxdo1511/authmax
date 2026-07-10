package ru.hbb.authmax.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.hbb.authmax.dto.request.user.ChangeEmailRequest;
import ru.hbb.authmax.dto.request.user.ChangePasswordRequest;
import ru.hbb.authmax.dto.request.user.UpdateProfileRequest;
import ru.hbb.authmax.dto.response.common.ApiResponse;
import ru.hbb.authmax.dto.response.user.ProfileResponse;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.service.avatar.AvatarService;
import ru.hbb.authmax.service.user.UserService;

@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER') or hasRole('TENANT_ADMIN') or hasRole('ADMIN')")
public class UserController {

    private final UserService userService;
    private final AvatarService avatarService;

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> profile(@AuthenticationPrincipal AuthmaxPrincipal principal) {
        User user = userService.requireUser(principal.getSubject());
        String avatarUrl = avatarService.urlForUser(user);
        return ResponseEntity.ok(ApiResponse.success(ProfileResponse.from(user, avatarUrl)));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<ProfileResponse>> updateProfile(
            @AuthenticationPrincipal AuthmaxPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        User updated = userService.updateProfile(principal.getSubject(), request);
        return ResponseEntity.ok(ApiResponse.success(
                ProfileResponse.from(updated, avatarService.urlForUser(updated))));
    }

    @PutMapping("/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal AuthmaxPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(principal.getSubject(), request);
        return ResponseEntity.ok(ApiResponse.success("Password changed"));
    }

    @PostMapping("/logout-all")
    public ResponseEntity<ApiResponse<Void>> logoutAll(@AuthenticationPrincipal AuthmaxPrincipal principal) {
        userService.logoutAllDevices(principal.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Logged out from all devices"));
    }

    @PutMapping("/email")
    public ResponseEntity<ApiResponse<Void>> changeEmail(
            @AuthenticationPrincipal AuthmaxPrincipal principal,
            @Valid @RequestBody ChangeEmailRequest request) {
        userService.changeEmail(principal.getSubject(), principal.getTenantKey(), request);
        return ResponseEntity.ok(ApiResponse.success("Email changed; verification required"));
    }
}
