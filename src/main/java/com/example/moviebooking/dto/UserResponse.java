package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Role;
import com.example.moviebooking.entity.UserAccount;

public record UserResponse(
        Long id,
        String name,
        String email,
        Role role
) {
    public static UserResponse from(UserAccount user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
