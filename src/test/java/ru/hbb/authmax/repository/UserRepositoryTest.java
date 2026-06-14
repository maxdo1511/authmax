package ru.hbb.authmax.repository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.hbb.authmax.entity.User;
import ru.hbb.authmax.integration.BaseIntegrationTest;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("UserRepository Integration Tests")
class UserRepositoryTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Should save and find user by email")
    void shouldSaveAndFindUserByEmail() {
        User user = User.builder()
            .email("test@example.com")
            .passwordHash("hashed_password")
            .firstName("John")
            .lastName("Doe")
            .build();

        user = userRepository.save(user);

        Optional<User> found = userRepository.findByEmail("test@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("test@example.com");
        assertThat(found.get().getFirstName()).isEqualTo("John");
        assertThat(found.get().getUid()).isNotNull();
    }

    @Test
    @DisplayName("Should find user by UID")
    void shouldFindUserByUid() {
        User user = User.builder()
            .email("test@example.com")
            .build();
        user = userRepository.save(user);

        Optional<User> found = userRepository.findByUid(user.getUid());

        assertThat(found).isPresent();
        assertThat(found.get().getUid()).isEqualTo(user.getUid());
    }

    @Test
    @DisplayName("Should find active user by email")
    void shouldFindActiveUserByEmail() {
        User activeUser = User.builder()
            .email("active@example.com")
            .isActive(true)
            .isDeleted(false)
            .build();
        userRepository.save(activeUser);

        User inactiveUser = User.builder()
            .email("inactive@example.com")
            .isActive(false)
            .isDeleted(false)
            .build();
        userRepository.save(inactiveUser);

        Optional<User> foundActive = userRepository.findActiveByEmail("active@example.com");
        Optional<User> foundInactive = userRepository.findActiveByEmail("inactive@example.com");

        assertThat(foundActive).isPresent();
        assertThat(foundInactive).isEmpty();
    }

    @Test
    @DisplayName("Should not find deleted user as active")
    void shouldNotFindDeletedUserAsActive() {
        User deletedUser = User.builder()
            .email("deleted@example.com")
            .isActive(true)
            .isDeleted(true)
            .deletedAt(LocalDateTime.now())
            .build();
        userRepository.save(deletedUser);

        Optional<User> found = userRepository.findActiveByEmail("deleted@example.com");

        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("Should find active user by UID")
    void shouldFindActiveUserByUid() {
        User user = User.builder()
            .email("test@example.com")
            .isActive(true)
            .isDeleted(false)
            .build();
        user = userRepository.save(user);

        Optional<User> found = userRepository.findActiveByUid(user.getUid());

        assertThat(found).isPresent();
    }

    @Test
    @DisplayName("Should check if email exists")
    void shouldCheckIfEmailExists() {
        User user = User.builder()
            .email("exists@example.com")
            .build();
        userRepository.save(user);

        boolean exists = userRepository.existsByEmail("exists@example.com");
        boolean notExists = userRepository.existsByEmail("notexists@example.com");

        assertThat(exists).isTrue();
        assertThat(notExists).isFalse();
    }

    @Test
    @DisplayName("Should check if active email exists")
    void shouldCheckIfActiveEmailExists() {
        User activeUser = User.builder()
            .email("active@example.com")
            .isActive(true)
            .isDeleted(false)
            .build();
        userRepository.save(activeUser);

        User inactiveUser = User.builder()
            .email("inactive@example.com")
            .isActive(false)
            .isDeleted(false)
            .build();
        userRepository.save(inactiveUser);

        boolean activeExists = userRepository.existsActiveByEmail("active@example.com");
        boolean inactiveExists = userRepository.existsActiveByEmail("inactive@example.com");

        assertThat(activeExists).isTrue();
        assertThat(inactiveExists).isFalse();
    }

    @Test
    @DisplayName("Should generate UUID automatically on save")
    void shouldGenerateUuidAutomaticallyOnSave() {
        User user = User.builder()
            .email("test@example.com")
            .build();

        user = userRepository.save(user);

        assertThat(user.getUid()).isNotNull();
        assertThat(user.getId()).isNotNull();
    }

    @Test
    @DisplayName("Should handle null password hash for OAuth users")
    void shouldHandleNullPasswordHashForOAuthUsers() {
        User oauthUser = User.builder()
            .email("oauth@example.com")
            .passwordHash(null)
            .emailVerified(true)
            .build();

        oauthUser = userRepository.save(oauthUser);

        Optional<User> found = userRepository.findByEmail("oauth@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getPasswordHash()).isNull();
        assertThat(found.get().getEmailVerified()).isTrue();
    }
}
