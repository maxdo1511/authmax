package ru.hbb.authmax.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("User Entity Tests")
class UserTest {

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder()
            .email("test@example.com")
            .passwordHash("hashed_password")
            .firstName("John")
            .lastName("Doe")
            .emailVerified(false)
            .isActive(true)
            .isDeleted(false)
            .build();
    }

    @Test
    @DisplayName("Should create user with default values")
    void shouldCreateUserWithDefaultValues() {
        User newUser = User.builder()
            .email("new@example.com")
            .build();

        assertThat(newUser.getEmail()).isEqualTo("new@example.com");
        assertThat(newUser.getEmailVerified()).isFalse();
        assertThat(newUser.getIsActive()).isTrue();
        assertThat(newUser.getIsDeleted()).isFalse();
    }

    @Test
    @DisplayName("Should generate UUID on prePersist")
    void shouldGenerateUuidOnPrePersist() {
        User newUser = User.builder()
            .email("test@example.com")
            .build();

        // Simulate @PrePersist
        newUser.onCreate();

        assertThat(newUser.getUid()).isNotNull();
    }

    @Test
    @DisplayName("Should not override existing UUID on prePersist")
    void shouldNotOverrideExistingUuidOnPrePersist() {
        UUID existingUid = UUID.randomUUID();
        User newUser = User.builder()
            .uid(existingUid)
            .email("test@example.com")
            .build();

        newUser.onCreate();

        assertThat(newUser.getUid()).isEqualTo(existingUid);
    }

    @Test
    @DisplayName("Should return full name when both first and last name present")
    void shouldReturnFullNameWhenBothNamesPresent() {
        assertThat(user.getFullName()).isEqualTo("John Doe");
    }

    @Test
    @DisplayName("Should return first name only when last name is null")
    void shouldReturnFirstNameOnlyWhenLastNameIsNull() {
        user.setLastName(null);
        assertThat(user.getFullName()).isEqualTo("John");
    }

    @Test
    @DisplayName("Should return last name only when first name is null")
    void shouldReturnLastNameOnlyWhenFirstNameIsNull() {
        user.setFirstName(null);
        assertThat(user.getFullName()).isEqualTo("Doe");
    }

    @Test
    @DisplayName("Should return email when both names are null")
    void shouldReturnEmailWhenBothNamesAreNull() {
        user.setFirstName(null);
        user.setLastName(null);
        assertThat(user.getFullName()).isEqualTo("test@example.com");
    }

    @Test
    @DisplayName("Should allow null password hash for OAuth-only users")
    void shouldAllowNullPasswordHashForOAuthOnlyUsers() {
        User oauthUser = User.builder()
            .email("oauth@example.com")
            .passwordHash(null)
            .emailVerified(true)
            .build();

        assertThat(oauthUser.getPasswordHash()).isNull();
        assertThat(oauthUser.getEmailVerified()).isTrue();
    }

    @Test
    @DisplayName("Should support soft delete")
    void shouldSupportSoftDelete() {
        user.setIsDeleted(true);
        user.setDeletedAt(LocalDateTime.now());

        assertThat(user.getIsDeleted()).isTrue();
        assertThat(user.getDeletedAt()).isNotNull();
    }
}
