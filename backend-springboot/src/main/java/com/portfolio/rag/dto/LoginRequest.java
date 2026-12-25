package com.portfolio.rag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Credentials for {@code POST /api/auth/login}. */
public record LoginRequest(@NotBlank @Size(max = 100) String username,
                           @NotBlank @Size(max = 200) String password) {

    /** Never print the password. */
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + "]";
    }
}
