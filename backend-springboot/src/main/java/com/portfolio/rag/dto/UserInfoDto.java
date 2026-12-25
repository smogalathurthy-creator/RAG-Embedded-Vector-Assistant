package com.portfolio.rag.dto;

import java.util.List;

/** Current authenticated principal. */
public record UserInfoDto(String username, List<String> roles) {
}
