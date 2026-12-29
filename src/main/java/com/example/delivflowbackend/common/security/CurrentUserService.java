package com.example.delivflowbackend.common.security;

import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.entity.UserStatus;
import com.example.delivflowbackend.common.util.EmailUtils;
import com.example.delivflowbackend.user.repository.IUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import java.util.UUID;

@Component
public class CurrentUserService {

    private static final Logger log = LoggerFactory.getLogger(CurrentUserService.class);
    private static final int MAX_SUBJECT_LENGTH = 255;
    private static final int MAX_EMAIL_LENGTH = 320;
    private static final int MAX_NAME_LENGTH = 160;
    private static final int USERNAME_SUFFIX_LENGTH = 9; // "_" + 8 hex chars

    private final IUserRepository userRepository;
    private final TransactionTemplate requiresNewTransaction;

    public CurrentUserService(IUserRepository userRepository) {
        this(userRepository, null);
    }

    @Autowired
    public CurrentUserService(
            IUserRepository userRepository,
            @Autowired(required = false) PlatformTransactionManager transactionManager) {
        this.userRepository = userRepository;
        if (transactionManager != null) {
            TransactionTemplate template = new TransactionTemplate(transactionManager);
            template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            this.requiresNewTransaction = template;
        } else {
            this.requiresNewTransaction = null;
        }
    }

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new AccessDeniedException("A valid Keycloak access token is required");
        }
        return requireLocalUser(jwt);
    }

    @Transactional
    public User updateCurrentUserProfile(String firstName, String lastName, String avatarUrl) {
        User user = getCurrentUser();
        if (firstName != null) {
            String normalized = firstName.trim();
            if (!normalized.isEmpty()) user.setFirstName(normalized);
        }
        if (lastName != null) {
            String normalized = lastName.trim();
            if (!normalized.isEmpty()) user.setLastName(normalized);
        }
        if (avatarUrl != null) {
            String normalized = avatarUrl.trim();
            user.setAvatarUrl(normalized.isEmpty() ? null : normalized);
        }
        return userRepository.save(user);
    }

    public User requireLocalUser(Jwt jwt) {
        return requireLocalUser(jwt == null ? null : jwt.getSubject(),
                jwt == null ? null : jwt.getClaims());
    }

    public User requireLocalUser(OidcUser oidcUser) {
        return requireLocalUser(oidcUser == null ? null : oidcUser.getSubject(),
                oidcUser == null ? null : oidcUser.getClaims());
    }

    private User requireLocalUser(String subject, Map<String, Object> claims) {
        if (subject == null || subject.isBlank() || subject.length() > MAX_SUBJECT_LENGTH) {
            log.warn("event=local_user_sync_denied reason=missing_or_invalid_subject");
            throw new AccessDeniedException("The access token has no subject");
        }

        Boolean tokenEmailVerified = booleanClaim(claims, "email_verified");
        User user = userRepository.findByKeycloakId(subject).orElse(null);
        if (user != null) {
            return requireActiveVerifiedUser(user, tokenEmailVerified);
        }
        if (!Boolean.TRUE.equals(tokenEmailVerified)) {
            log.warn("event=local_user_sync_denied reason=unverified_email_claim tokenEmailVerified={}",
                    Boolean.TRUE.equals(tokenEmailVerified));
            throw new AccessDeniedException("An active, verified account is required");
        }

        String email = EmailUtils.normalizeEmail(stringClaim(claims, "email"));
        if (email == null || email.isBlank() || email.length() > MAX_EMAIL_LENGTH) {
            log.warn("event=local_user_sync_denied reason=missing_or_invalid_email_claim");
            throw new AccessDeniedException("A verified email address is required");
        }

        String preferredUsername = normalizedClaim(claims, "preferred_username");
        if (preferredUsername == null) {
            preferredUsername = email;
        }
        ProfileNames names = resolveProfileNames(
                normalizedClaim(claims, "given_name"),
                normalizedClaim(claims, "family_name"));
        String firstName = names.firstName();
        String lastName = names.lastName();
        if (preferredUsername.length() > MAX_EMAIL_LENGTH
                || tooLong(firstName, MAX_NAME_LENGTH)
                || tooLong(lastName, MAX_NAME_LENGTH)) {
            log.warn("event=local_user_sync_denied reason=invalid_profile_claim_length");
            throw new AccessDeniedException("The access token contains invalid profile claims");
        }

        if (userRepository.findByEmail(email).isPresent()) {
            log.warn("event=local_user_sync_denied reason=email_exists_with_different_keycloak_id");
            throw new AccessDeniedException("A local profile already exists for this email");
        }

        String username = resolveAvailableUsername(preferredUsername, email);
        return persistNewProfile(subject, email, username, firstName, lastName, tokenEmailVerified, true);
    }

    private User persistNewProfile(
            String subject,
            String email,
            String username,
            String firstName,
            String lastName,
            Boolean tokenEmailVerified,
            boolean allowUsernameRetry) {
        User newUser = new User();
        newUser.setKeycloakId(subject);
        newUser.setUsername(username);
        newUser.setEmail(email);
        newUser.setFirstName(firstName);
        newUser.setLastName(lastName);
        newUser.setEmailVerified(true);
        newUser.setStatus(UserStatus.ACTIVE);

        try {
            return saveInIsolatedTransaction(newUser);
        } catch (DataIntegrityViolationException duplicate) {
            User winningProfile = userRepository.findByKeycloakId(subject).orElse(null);
            if (winningProfile != null) {
                log.info("event=local_user_sync_recovered reason=concurrent_profile_insert_resolved");
                return requireActiveVerifiedUser(winningProfile, tokenEmailVerified);
            }
            if (userRepository.findByEmail(email).isPresent()) {
                log.warn("event=local_user_sync_denied reason=email_exists_with_different_keycloak_id");
                throw new AccessDeniedException("A local profile already exists for this email", duplicate);
            }
            if (allowUsernameRetry && userRepository.findByUsernameIgnoreCase(username).isPresent()) {
                log.info("event=local_user_sync_username_fallback reason=concurrent_username_collision");
                return persistNewProfile(
                        subject, email, uniqueUsernameFallback(email), firstName, lastName, tokenEmailVerified, false);
            }
            log.warn("event=local_user_sync_failed reason=unexpected_data_integrity_violation");
            throw duplicate;
        }
    }

    private User saveInIsolatedTransaction(User newUser) {
        if (requiresNewTransaction == null) {
            return userRepository.save(newUser);
        }
        return requiresNewTransaction.execute(status -> userRepository.save(newUser));
    }

    private String resolveAvailableUsername(String preferredUsername, String email) {
        if (userRepository.findByUsernameIgnoreCase(preferredUsername).isEmpty()) {
            return preferredUsername;
        }
        log.info("event=local_user_sync_username_fallback reason=username_already_in_use");
        if (!preferredUsername.equalsIgnoreCase(email)
                && userRepository.findByUsernameIgnoreCase(email).isEmpty()) {
            return email;
        }
        return uniqueUsernameFallback(email);
    }

    private String uniqueUsernameFallback(String base) {
        int maxBaseLength = MAX_EMAIL_LENGTH - USERNAME_SUFFIX_LENGTH;
        String prefix = base.length() <= maxBaseLength ? base : base.substring(0, maxBaseLength);
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return prefix + "_" + suffix;
    }

    private User requireActiveVerifiedUser(User user, Boolean tokenEmailVerified) {
        if (user.getStatus() != UserStatus.ACTIVE
                || !Boolean.TRUE.equals(user.getEmailVerified())
                || !Boolean.TRUE.equals(tokenEmailVerified)) {
            log.warn("event=local_user_sync_denied reason=existing_user_not_active_or_verified status={} localEmailVerified={} tokenEmailVerified={}",
                    user.getStatus(), Boolean.TRUE.equals(user.getEmailVerified()), Boolean.TRUE.equals(tokenEmailVerified));
            throw new AccessDeniedException("An active, verified account is required");
        }
        return user;
    }

    private String normalizedClaim(Map<String, Object> claims, String name) {
        String value = stringClaim(claims, name);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String stringClaim(Map<String, Object> claims, String name) {
        if (claims == null || !(claims.get(name) instanceof String value)) {
            return null;
        }
        return value;
    }

    private Boolean booleanClaim(Map<String, Object> claims, String name) {
        if (claims == null || !(claims.get(name) instanceof Boolean value)) {
            return null;
        }
        return value;
    }

    private boolean tooLong(String value, int maximumLength) {
        return value != null && value.length() > maximumLength;
    }

    /**
     * Normalizes partial Google/OIDC names on first-time local profile provisioning only:
     * - Both present: preserve both.
     * - Exactly one present: copy the available value into the missing field.
     * - Neither present: keep both null without inventing values.
     */
    static ProfileNames resolveProfileNames(String givenName, String familyName) {
        if (givenName != null && familyName != null) {
            return new ProfileNames(givenName, familyName);
        }
        if (givenName != null) {
            return new ProfileNames(givenName, givenName);
        }
        if (familyName != null) {
            return new ProfileNames(familyName, familyName);
        }
        return new ProfileNames(null, null);
    }

    record ProfileNames(String firstName, String lastName) {
    }
}
