package com.ant.dealshield.dto;

import com.ant.dealshield.enums.Role;
import com.ant.dealshield.validation.AllowedRegistrationRole;
import com.ant.dealshield.validation.BcryptPasswordLength;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

@JsonDeserialize(using = RegistrationRequestDeserializer.class)
public record RegistrationRequest(
        @NotBlank(message = "Name must not be blank")
        String name,
        @NotBlank(message = "Email must not be blank")
        @Email(message = "Email must be a valid email address")
        String email,
        @NotBlank(message = "Password must not be blank")
        @Size(min = 8, message = "Password must be at least 8 characters long")
        @BcryptPasswordLength
        String password,
        @NotNull(message = "Role must not be null")
        @AllowedRegistrationRole
        Role role) {

    public RegistrationRequest {
        if (role == null) {
            role = Role.CUSTOMER;
        }
    }

    public RegistrationRequest(String name, String email, String password) {
        this(name, email, password, Role.CUSTOMER);
    }
}
