package com.example.delivflowbackend.user.service;

import com.example.delivflowbackend.auth.service.KeycloakAuthService;
import com.example.delivflowbackend.user.dto.UserDTO;
import com.example.delivflowbackend.user.dto.UserRequestDTO;
import com.example.delivflowbackend.user.entity.User;
import com.example.delivflowbackend.user.entity.UserStatus;
import com.example.delivflowbackend.user.form.UserFilterForm;
import com.example.delivflowbackend.user.mapper.UserMapper;
import com.example.delivflowbackend.user.repository.IUserRepository;
import com.example.delivflowbackend.user.specification.UserSpecification;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private IUserRepository userRepository;
    @Mock
    private UserMapper userMapper;
    @Mock
    private ObjectProvider<KeycloakAuthService> keycloakAuthServiceProvider;
    @Mock
    private KeycloakAuthService keycloakAuthService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, userMapper, keycloakAuthServiceProvider);
    }

    @Test
    void disableUserSynchronizesDisableToKeycloakAndUpdatesLocalStatus() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setKeycloakId("kc-123");
        user.setStatus(UserStatus.ACTIVE);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(keycloakAuthServiceProvider.getIfAvailable()).thenReturn(keycloakAuthService);

        userService.disableUser(id);

        verify(keycloakAuthService).disableUser("kc-123");
        assertThat(user.getStatus()).isEqualTo(UserStatus.DISABLED);
        assertThat(user.getDeactivatedAt()).isNotNull();
        verify(userRepository).save(user);
    }

    @Test
    void updateUserSynchronizesProfileAndStatusChangesToKeycloak() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setKeycloakId("kc-456");
        user.setEmail("old@example.com");
        user.setFirstName("Old");
        user.setLastName("Name");
        user.setStatus(UserStatus.ACTIVE);

        UserRequestDTO request = new UserRequestDTO();
        request.setEmail("New@Example.com");
        request.setDisplayName("New User");
        request.setStatus("DISABLED");

        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(keycloakAuthServiceProvider.getIfAvailable()).thenReturn(keycloakAuthService);
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toDTO(user)).thenReturn(new UserDTO());
        org.mockito.Mockito.doAnswer(inv -> {
            user.setFirstName("New");
            user.setLastName("User");
            return null;
        }).when(userMapper).updateEntityFromDTO(request, user);

        userService.updateUser(id, request);

        verify(keycloakAuthService).updateUserProfile("kc-456", "new@example.com", "New", "User", Boolean.FALSE);
        assertThat(user.getStatus()).isEqualTo(UserStatus.DISABLED);
        assertThat(user.getDeactivatedAt()).isNotNull();
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void userSpecificationDisplayNameSearchQueriesFirstLastUsernameNeverRemovedDisplayName() {
        UserFilterForm form = new UserFilterForm();
        form.setDisplayNameSearch("Nguyen");

        Root<User> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path stringPath = mock(Path.class);
        Expression<String> stringExpr = mock(Expression.class);
        Predicate predicate = mock(Predicate.class);

        when(root.get("firstName")).thenReturn(stringPath);
        when(root.get("lastName")).thenReturn(stringPath);
        when(root.get("username")).thenReturn(stringPath);
        when(cb.coalesce(any(), anyString())).thenReturn(stringExpr);
        when(cb.concat(any(Expression.class), anyString())).thenReturn(stringExpr);
        when(cb.concat(any(Expression.class), any(Expression.class))).thenReturn(stringExpr);
        when(cb.lower(any())).thenReturn(stringExpr);
        when(cb.like(any(Expression.class), anyString())).thenReturn(predicate);
        when(cb.or(any(Predicate.class), any(Predicate.class), any(Predicate.class), any(Predicate.class)))
                .thenReturn(predicate);
        when(cb.and(any(Predicate[].class))).thenReturn(predicate);

        UserSpecification.buildWhere(form).toPredicate(root, query, cb);

        verify(root, never()).get("displayName");
        verify(root, org.mockito.Mockito.atLeastOnce()).get("firstName");
        verify(root, org.mockito.Mockito.atLeastOnce()).get("lastName");
        verify(root).get("username");
    }
}
