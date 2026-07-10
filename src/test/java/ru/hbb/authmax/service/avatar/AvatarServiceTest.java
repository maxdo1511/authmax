package ru.hbb.authmax.service.avatar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.hbb.authmax.config.AvatarProperties;
import ru.hbb.authmax.entity.Tenant;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.exception.AvatarDisabledException;
import ru.hbb.authmax.exception.AvatarTooLargeException;
import ru.hbb.authmax.exception.UnsupportedAvatarFormatException;
import ru.hbb.authmax.repository.TenantRepository;
import ru.hbb.authmax.repository.UserRepository;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AvatarServiceTest {

    private AvatarProperties props;
    private AvatarImageProcessor processor;
    private AvatarStorageService storage;
    private UserRepository userRepository;
    private TenantRepository tenantRepository;
    private AvatarService service;

    private final UUID uid = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        props = new AvatarProperties();
        props.setEnabled(true);
        processor = mock(AvatarImageProcessor.class);
        storage = mock(AvatarStorageService.class);
        userRepository = mock(UserRepository.class);
        tenantRepository = mock(TenantRepository.class);
        service = new AvatarService(props, processor, storage, userRepository, tenantRepository);

        Tenant tenant = Tenant.builder().tenantKey("acme").build();
        when(tenantRepository.findByTenantKey("acme")).thenReturn(Optional.of(tenant));
        User user = User.builder().uid(uid).email("u@acme.io").build();
        when(userRepository.findActiveByUid(uid)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void uploadStoresProcessedImageAndPersistsKey() {
        when(processor.sniff(any())).thenReturn("png");
        when(processor.process(any())).thenReturn(new ProcessedImage(new byte[]{1, 2}, "image/png", "png"));
        when(storage.url(anyString(), anyString(), any())).thenReturn("https://cdn/x.png?v=1");

        AvatarService.AvatarView view = service.upload("acme", uid.toString(), new byte[]{9}, 1);

        verify(storage).put(anyString(), any(), eq("image/png"));
        verify(userRepository).save(argThat(u -> u.getAvatarKey() != null
                && "image/png".equals(u.getAvatarContentType())
                && u.getAvatarUpdatedAt() != null));
        assertThat(view.url()).isEqualTo("https://cdn/x.png?v=1");
    }

    @Test
    void uploadRejectsWhenFeatureDisabledForTenant() {
        Tenant off = Tenant.builder().tenantKey("acme").allowAvatars(false).build();
        when(tenantRepository.findByTenantKey("acme")).thenReturn(Optional.of(off));

        assertThatThrownBy(() -> service.upload("acme", uid.toString(), new byte[]{9}, 1))
                .isInstanceOf(AvatarDisabledException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void uploadRejectsOversizeBeforeProcessing() {
        props.setMaxFileSizeBytes(10);

        assertThatThrownBy(() -> service.upload("acme", uid.toString(), new byte[20], 20))
                .isInstanceOf(AvatarTooLargeException.class);
        verifyNoInteractions(processor);
    }

    @Test
    void uploadRejectsDisallowedFormat() {
        props.setAllowedFormats(java.util.List.of("png"));
        when(processor.sniff(any())).thenReturn("gif");

        assertThatThrownBy(() -> service.upload("acme", uid.toString(), new byte[]{9}, 1))
                .isInstanceOf(UnsupportedAvatarFormatException.class);
    }

    @Test
    void enabledForUsesTenantOverrideThenGlobal() {
        assertThat(service.enabledFor(Tenant.builder().build())).isTrue(); // global true
        assertThat(service.enabledFor(Tenant.builder().allowAvatars(false).build())).isFalse();
        props.setEnabled(false);
        assertThat(service.enabledFor(Tenant.builder().build())).isFalse();
        assertThat(service.enabledFor(Tenant.builder().allowAvatars(true).build())).isTrue();
    }
}
