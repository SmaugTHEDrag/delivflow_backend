package com.example.delivflowbackend.user.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.delivflowbackend.user.dto.UserDTO;
import com.example.delivflowbackend.user.dto.UserRequestDTO;
import com.example.delivflowbackend.user.entity.User;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class UserMapperTest {

    private final UserMapper userMapper = Mappers.getMapper(UserMapper.class);

    @Test
    void mapsFirstAndLastNameToDisplayName() {
        User user = User.builder().firstName("Thai").lastName("Nguyen").build();

        UserDTO result = userMapper.toDTO(user);

        assertThat(result.getDisplayName()).isEqualTo("Thai Nguyen");
    }

    @Test
    void updatesNameAndAvatarWithoutChangingIdentityFields() {
        User user = User.builder()
                .keycloakId("keycloak-id")
                .username("thainguyen")
                .firstName("Old")
                .lastName("Name")
                .build();
        UserRequestDTO request = new UserRequestDTO();
        request.setDisplayName("New Name");
        request.setAvatarUrl("https://example.com/avatar.png");

        userMapper.updateEntityFromDTO(request, user);

        assertThat(user.getFirstName()).isEqualTo("New");
        assertThat(user.getLastName()).isEqualTo("Name");
        assertThat(user.getAvatarUrl()).isEqualTo("https://example.com/avatar.png");
        assertThat(user.getKeycloakId()).isEqualTo("keycloak-id");
        assertThat(user.getUsername()).isEqualTo("thainguyen");
    }

    @Test
    void leavesNameUnchangedWhenDisplayNameIsNull() {
        User user = User.builder().firstName("Thai").lastName("Nguyen").build();

        userMapper.updateEntityFromDTO(new UserRequestDTO(), user);

        assertThat(user.getFirstName()).isEqualTo("Thai");
        assertThat(user.getLastName()).isEqualTo("Nguyen");
    }
}
