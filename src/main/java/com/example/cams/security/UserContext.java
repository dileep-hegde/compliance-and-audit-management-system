package com.example.cams.security;

public record UserContext(Long userId, String userName, String role, Long organizationId) {

    public boolean hasRole(String required) {
        return role != null && role.equalsIgnoreCase(required);
    }
}
