package ru.hbb.authmax.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.integration.BaseIntegrationTest;
import ru.hbb.authmax.security.AuthmaxPrincipal;
import ru.hbb.authmax.service.avatar.AvatarStorageService;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end avatar CRUD over MockMvc. The tenant is carried on the authenticated principal
 * (the controller reads {@code principal.getTenantKey()}), so no ThreadLocal setup is needed.
 * S3 is mocked at the {@link AvatarStorageService} port — no live bucket.
 */
@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.avatar.enabled=true"})
class AvatarControllerIntegrationTest extends BaseIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    AvatarStorageService storage;

    private byte[] png() throws Exception {
        BufferedImage img = new BufferedImage(600, 600, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private UsernamePasswordAuthenticationToken authFor(User user) {
        AuthmaxPrincipal principal = AuthmaxPrincipal.builder()
                .type(AuthmaxPrincipal.Type.USER)
                .subject(user.getUid().toString())
                .tenantKey("default")
                .role("USER")
                .email(user.getEmail())
                .build();
        return new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    @Test
    void uploadThenGetThenDelete() throws Exception {
        when(storage.url(anyString(), any(), any())).thenReturn("https://cdn/a.png?v=1");
        User user = userRepository.saveAndFlush(User.builder()
                .uid(UUID.randomUUID()).email("av@ex.com").build());
        var auth = authFor(user);

        mockMvc.perform(multipart("/api/v1/user/avatar")
                        .file(new MockMultipartFile("file", "a.png", "image/png", png()))
                        .with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value("https://cdn/a.png?v=1"));

        mockMvc.perform(get("/api/v1/user/avatar").with(authentication(auth)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/user/avatar").with(authentication(auth)))
                .andExpect(status().isOk());
    }
}
