package ru.hbb.authmax.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.integration.BaseIntegrationTest;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.security.TenantContext;
import ru.hbb.authmax.service.avatar.AvatarStorageService;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.avatar.enabled=true"})
class AvatarPropagationIntegrationTest extends BaseIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    AvatarStorageService storage;

    @Test
    void profileIncludesAvatarUrl() throws Exception {
        when(storage.url(anyString(), any(), any())).thenReturn("https://cdn/p.png?v=9");
        User user = userRepository.saveAndFlush(User.builder()
                .uid(UUID.randomUUID()).email("p@ex.com")
                .avatarKey("avatars/p.png").avatarContentType("image/png")
                .avatarUpdatedAt(LocalDateTime.now()).build());
        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                AuthmaxPrincipal.builder().type(AuthmaxPrincipal.Type.USER)
                        .subject(user.getUid().toString()).tenantKey("default").role("USER")
                        .email(user.getEmail()).build(),
                null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")));

        TenantContext.set("default");
        try {
            mockMvc.perform(get("/api/v1/user/profile").with(authentication(auth)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.avatarUrl").value("https://cdn/p.png?v=9"));
        } finally {
            TenantContext.clear();
        }
    }
}
