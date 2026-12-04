package com.ant.dealshield.dto;

import com.ant.dealshield.enums.Role;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

public class RegistrationRequestDeserializer extends ValueDeserializer<RegistrationRequest> {

    @Override
    public RegistrationRequest deserialize(
            JsonParser parser,
            DeserializationContext context) throws JacksonException {
        JsonNode node = context.readTree(parser);
        if (!node.isObject()) {
            throw DatabindException.from(parser, "Registration request must be an object");
        }

        JsonNode roleNode = node.get("role");
        Role role = null;
        if (roleNode != null) {
            if (roleNode.isNull()) {
                throw DatabindException.from(parser, "Role must not be null");
            }
            if (!roleNode.isTextual()) {
                throw DatabindException.from(parser, "Role must be a string");
            }
            try {
                role = Role.valueOf(roleNode.textValue());
            } catch (IllegalArgumentException exception) {
                throw DatabindException.from(
                        parser, "Role must be CUSTOMER or BUSINESS_OWNER", exception);
            }
            if (role != Role.CUSTOMER && role != Role.BUSINESS_OWNER) {
                throw DatabindException.from(
                        parser, "Role must be CUSTOMER or BUSINESS_OWNER");
            }
        }

        return new RegistrationRequest(
                getText(node, "name", parser),
                getText(node, "email", parser),
                getText(node, "password", parser),
                role);
    }

    private String getText(JsonNode node, String field, JsonParser parser)
            throws JacksonException {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw DatabindException.from(parser, field + " must be a string");
        }
        return value.textValue();
    }
}
