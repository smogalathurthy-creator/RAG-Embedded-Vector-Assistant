package com.portfolio.rag.security;

import com.portfolio.rag.config.SecurityProperties;
import com.portfolio.rag.dto.LoginResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Issues short-lived HS256 JWT access tokens for authenticated users.
 */
@Slf4j
@Service
public class JwtTokenService {

    public static final String ROLES_CLAIM = "roles";

    private final JwtEncoder jwtEncoder;
    private final SecurityProperties securityProperties;
    private final Clock clock;

    /**
     * @param jwtEncoder         encoder configured with the shared secret
     * @param securityProperties security settings
     * @param clock              clock
     */
    public JwtTokenService(JwtEncoder jwtEncoder, SecurityProperties securityProperties, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.securityProperties = securityProperties;
        this.clock = clock;
    }

    /**
     * @param authentication successful authentication
     * @return signed token response
     */
    public LoginResponse issueToken(Authentication authentication) {
        Instant now = clock.instant();
        Instant expiry = now.plus(securityProperties.jwt().ttl());
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(a -> a.startsWith("ROLE_") ? a.substring(5) : a)
                .toList();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(securityProperties.jwt().issuer())
                .issuedAt(now)
                .expiresAt(expiry)
                .subject(authentication.getName())
                .claim(ROLES_CLAIM, roles)
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", securityProperties.jwt().ttl().toSeconds(),
                authentication.getName(), roles);
    }
}
