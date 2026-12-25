package com.portfolio.rag.controller;

import com.portfolio.rag.dto.LoginRequest;
import com.portfolio.rag.dto.LoginResponse;
import com.portfolio.rag.dto.UserInfoDto;
import com.portfolio.rag.exception.LoginLockedException;
import com.portfolio.rag.security.JwtTokenService;
import com.portfolio.rag.security.LoginAttemptService;
import com.portfolio.rag.service.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication endpoints.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;
    private final LoginAttemptService loginAttemptService;
    private final AuditService auditService;

    /**
     * @param request credentials
     * @return JWT access token
     */
    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Authenticate and obtain a JWT access token")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        String username = request.username().trim();
        if (loginAttemptService.isLocked(username)) {
            auditService.recordFor(username, "LOGIN", "USER", username, AuditService.FAILURE, "locked");
            throw new LoginLockedException("Too many failed attempts. Try again later.");
        }
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.password()));
            loginAttemptService.loginSucceeded(username);
            auditService.recordFor(username, "LOGIN", "USER", username, AuditService.SUCCESS, null);
            return jwtTokenService.issueToken(auth);
        } catch (AuthenticationException ex) {
            loginAttemptService.loginFailed(username);
            auditService.recordFor(username, "LOGIN", "USER", username, AuditService.FAILURE, "bad credentials");
            throw ex;
        }
    }

    /**
     * @param authentication current principal
     * @return username and roles
     */
    @GetMapping("/me")
    @Operation(summary = "Current user")
    public UserInfoDto me(Authentication authentication) {
        return new UserInfoDto(authentication.getName(), authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).map(a -> a.replaceFirst("^ROLE_", "")).toList());
    }
}
