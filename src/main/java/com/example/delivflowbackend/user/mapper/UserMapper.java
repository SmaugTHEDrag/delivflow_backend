package com.example.delivflowbackend.user.mapper;

import com.example.delivflowbackend.user.dto.UserDTO;
import com.example.delivflowbackend.user.dto.UserRequestDTO;
import com.example.delivflowbackend.user.entity.User;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "displayName", expression = "java(formatDisplayName(user))")
    UserDTO toDTO(User user);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "keycloakId", ignore = true)
    @Mapping(target = "username", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "emailVerified", ignore = true)
    @Mapping(target = "deactivatedAt", ignore = true)
    @Mapping(target = "lastLoginAt", ignore = true)
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "firstName", source = "displayName", qualifiedByName = "firstName")
    @Mapping(target = "lastName", source = "displayName", qualifiedByName = "lastName")
    void updateEntityFromDTO(UserRequestDTO userRequestDTO, @MappingTarget User existingUser);

    default String formatDisplayName(User user) {
        if (user.getFirstName() == null) return user.getLastName();
        if (user.getLastName() == null || user.getLastName().isBlank()) return user.getFirstName();
        return user.getFirstName() + " " + user.getLastName();
    }

    @Named("firstName")
    default String firstNameFromDisplayName(String displayName) {
        int separator = displayName.indexOf(' ');
        return separator < 0 ? displayName : displayName.substring(0, separator);
    }

    @Named("lastName")
    default String lastNameFromDisplayName(String displayName) {
        int separator = displayName.indexOf(' ');
        return separator < 0 ? "" : displayName.substring(separator + 1);
    }
}