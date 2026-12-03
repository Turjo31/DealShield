package com.ant.dealshield.validation;

import com.ant.dealshield.enums.Role;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class AllowedRegistrationRoleValidator
        implements ConstraintValidator<AllowedRegistrationRole, Role> {

    @Override
    public boolean isValid(Role role, ConstraintValidatorContext context) {
        return role == null || role == Role.CUSTOMER || role == Role.BUSINESS_OWNER;
    }
}
