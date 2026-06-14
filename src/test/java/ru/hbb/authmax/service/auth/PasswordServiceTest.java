package ru.hbb.authmax.service.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("PasswordService Tests")
class PasswordServiceTest {

    @Autowired
    private PasswordService passwordService;

    @Test
    @DisplayName("Should hash password")
    void shouldHashPassword() {
        // Arrange
        String rawPassword = "SecurePass123";

        // Act
        String hashedPassword = passwordService.hashPassword(rawPassword);

        // Assert
        assertThat(hashedPassword).isNotNull();
        assertThat(hashedPassword).isNotEqualTo(rawPassword);
        assertThat(hashedPassword).startsWith("$2"); // BCrypt prefix
    }

    @Test
    @DisplayName("Should generate different hashes for same password (salt)")
    void shouldGenerateDifferentHashesForSamePassword() {
        // Arrange
        String rawPassword = "SecurePass123";

        // Act
        String hash1 = passwordService.hashPassword(rawPassword);
        String hash2 = passwordService.hashPassword(rawPassword);

        // Assert
        assertThat(hash1).isNotEqualTo(hash2); // Different salts
    }

    @Test
    @DisplayName("Should verify correct password")
    void shouldVerifyCorrectPassword() {
        // Arrange
        String rawPassword = "SecurePass123";
        String hashedPassword = passwordService.hashPassword(rawPassword);

        // Act
        boolean matches = passwordService.verifyPassword(rawPassword, hashedPassword);

        // Assert
        assertThat(matches).isTrue();
    }

    @Test
    @DisplayName("Should reject incorrect password")
    void shouldRejectIncorrectPassword() {
        // Arrange
        String rawPassword = "SecurePass123";
        String wrongPassword = "WrongPassword";
        String hashedPassword = passwordService.hashPassword(rawPassword);

        // Act
        boolean matches = passwordService.verifyPassword(wrongPassword, hashedPassword);

        // Assert
        assertThat(matches).isFalse();
    }

    @Test
    @DisplayName("Should accept strong password (8+ chars, letters and digits)")
    void shouldAcceptStrongPassword() {
        // Act & Assert
        assertThat(passwordService.isPasswordStrong("SecurePass123")).isTrue();
        assertThat(passwordService.isPasswordStrong("MyP@ssw0rd")).isTrue();
        assertThat(passwordService.isPasswordStrong("test1234")).isTrue();
    }

    @Test
    @DisplayName("Should reject password shorter than 8 characters")
    void shouldRejectShortPassword() {
        // Act & Assert
        assertThat(passwordService.isPasswordStrong("Pass1")).isFalse();
        assertThat(passwordService.isPasswordStrong("abc123")).isFalse();
    }

    @Test
    @DisplayName("Should reject password without letters")
    void shouldRejectPasswordWithoutLetters() {
        // Act & Assert
        assertThat(passwordService.isPasswordStrong("12345678")).isFalse();
        assertThat(passwordService.isPasswordStrong("!@#$%^&*")).isFalse();
    }

    @Test
    @DisplayName("Should reject password without digits")
    void shouldRejectPasswordWithoutDigits() {
        // Act & Assert
        assertThat(passwordService.isPasswordStrong("NoDigitsHere")).isFalse();
        assertThat(passwordService.isPasswordStrong("abcdefgh")).isFalse();
    }

    @Test
    @DisplayName("Should reject null password")
    void shouldRejectNullPassword() {
        // Act & Assert
        assertThat(passwordService.isPasswordStrong(null)).isFalse();
    }
}
