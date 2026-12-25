package com.portfolio.rag.dto;

import java.util.List;

/** Issued access token. */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, String username, List<String> roles) {
}
