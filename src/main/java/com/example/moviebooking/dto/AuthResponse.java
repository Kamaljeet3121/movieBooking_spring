package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Role;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        Role role
) {
    public static AuthResponse bearer(String token, long expiresInSeconds, Role role) {
        return new AuthResponse(token, "Bearer", expiresInSeconds, role);
    }
}
