package com.example.delivflowbackend.common.security;

import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.entity.UserStatus;
import com.example.delivflowbackend.user.repository.IUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KeycloakSocialLoginSyncTest {

    @Mock
    private IUserRepository userRepository;

    @InjectMocks
    private CurrentUserService currentUserService;

    private static Jwt googleJwt(String subject, String email, boolean emailVerified) {
        return Jwt.withTokenValue("google-access-token")
                .header("alg", "RS256")
                .issuer("http://localhost:8180/realms/delivflow")
                .subject(subject)
                .claim("email", email)
                .claim("preferred_username", email)
                .claim("given_name", "John")
                .claim("family_name", "Doe")
                .claim("email_verified", emailVerified)
                .build();
    }

    @Test
    void googleJwtWithVerifiedEmailCreatesLocalProfile() {
        Jwt googleJwt = googleJwt("google-subject-123", "user@gmail.com", true);

        when(userRepository.findByKeycloakId("google-subject-123")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = currentUserService.requireLocalUser(googleJwt);

        assertThat(result.getKeycloakId()).isEqualTo("google-subject-123");
        assertThat(result.getEmail()).isEqualTo("user@gmail.com");
        assertThat(result.getUsername()).isEqualTo("user@gmail.com");
        assertThat(result.getFirstName()).isEqualTo("John");
        assertThat(result.getLastName()).isEqualTo("Doe");
        assertThat(result.getEmailVerified()).isTrue();
        assertThat(result.getStatus()).isEqualTo(UserStatus.ACTIVE);
        verify(userRepository).findByKeycloakId("google-subject-123");
        verify(userRepository).save(any(User.class));
    }

    @Test
    void repeatedGoogleLoginDoesNotCreateDuplicate() {
        Jwt googleJwt = googleJwt("google-subject-123", "user@gmail.com", true);

        User existing = new User();
        existing.setKeycloakId("google-subject-123");
        existing.setEmail("user@gmail.com");
        existing.setUsername("user@gmail.com");
        existing.setEmailVerified(true);
        existing.setStatus(UserStatus.ACTIVE);
        when(userRepository.findByKeycloakId("google-subject-123")).thenReturn(Optional.of(existing));

        User result = currentUserService.requireLocalUser(googleJwt);

        assertThat(result).isSameAs(existing);
        verify(userRepository, never()).save(any());
    }

    @Test
    void googleJwtWithUnverifiedEmailIsRejectedWithoutCreatingProfile() {
        Jwt googleJwt = googleJwt("google-subject-456", "unverified@gmail.com", false);

        when(userRepository.findByKeycloakId("google-subject-456")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> currentUserService.requireLocalUser(googleJwt))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("An active, verified account is required");
        verify(userRepository, never()).save(any());
    }

    @Test
    void googleJwtWithNoEmailIsRejectedWithoutCreatingProfile() {
        Jwt googleJwt = Jwt.withTokenValue("google-access-token")
                .header("alg", "RS256")
                .issuer("http://localhost:8180/realms/delivflow")
                .subject("google-subject-789")
                .claim("email_verified", true)
                .build();

        when(userRepository.findByKeycloakId("google-subject-789")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> currentUserService.requireLocalUser(googleJwt))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("verified email address is required");
        verify(userRepository, never()).save(any());
    }

    @Test
    void jwtWithNoSubjectIsRejected() {
        Jwt noSubject = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .issuer("http://localhost:8180/realms/delivflow")
                .claim("email_verified", true)
                .build();

        assertThatThrownBy(() -> currentUserService.requireLocalUser(noSubject))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("The access token has no subject");
    }

    @Test
    void existingEmailPasswordUserStillWorksAfterGoogleSupportAdded() {
        Jwt passwordJwt = Jwt.withTokenValue("password-access-token")
                .header("alg", "RS256")
                .issuer("http://localhost:8180/realms/delivflow")
                .subject("password-subject-abc")
                .claim("email", "user@example.com")
                .claim("email_verified", true)
                .build();

        User existing = new User();
        existing.setKeycloakId("password-subject-abc");
        existing.setEmail("user@example.com");
        existing.setUsername("user@example.com");
        existing.setEmailVerified(true);
        existing.setStatus(UserStatus.ACTIVE);
        when(userRepository.findByKeycloakId("password-subject-abc")).thenReturn(Optional.of(existing));

        User result = currentUserService.requireLocalUser(passwordJwt);

        assertThat(result).isSameAs(existing);
        verify(userRepository, never()).save(any());
    }

    @Test
    void emailIsNormalizedToLowercaseWhenCreatingFromGoogleJwt() {
        Jwt googleJwt = googleJwt("google-subject-mixed", "User@Example.COM", true);

        when(userRepository.findByKeycloakId("google-subject-mixed")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            assertThat(u.getEmail()).isEqualTo("user@example.com");
            return u;
        });

        currentUserService.requireLocalUser(googleJwt);
    }

    @Test
    void doesNotAutoLinkByMatchingEmailWithDifferentKeycloakId() {
        Jwt googleJwt = googleJwt("google-subject-distinct", "user@gmail.com", true);

        when(userRepository.findByKeycloakId("google-subject-distinct")).thenReturn(Optional.empty());
        User existing = new User();
        existing.setKeycloakId("password-subject");
        existing.setEmail("user@gmail.com");
        existing.setUsername("user");
        existing.setEmailVerified(true);
        existing.setStatus(UserStatus.ACTIVE);
        when(userRepository.findByEmail("user@gmail.com")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> currentUserService.requireLocalUser(googleJwt))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("local profile already exists");
        verify(userRepository, never()).save(any());
    }

    @Test
    void concurrentDuplicateCreationReturnsTheWinningProfileForTheSameSubject() {
        Jwt googleJwt = googleJwt("google-subject-race", "race@gmail.com", true);
        User winner = new User();
        winner.setKeycloakId("google-subject-race");
        winner.setEmail("race@gmail.com");
        winner.setUsername("race");
        winner.setEmailVerified(true);
        winner.setStatus(UserStatus.ACTIVE);

        when(userRepository.findByKeycloakId("google-subject-race"))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(userRepository.findByEmail("race@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        User result = currentUserService.requireLocalUser(googleJwt);

        assertThat(result).isSameAs(winner);
        verify(userRepository, times(2)).findByKeycloakId("google-subject-race");
    }
}