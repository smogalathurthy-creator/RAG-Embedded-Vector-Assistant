package com.portfolio.rag.security;

import com.portfolio.rag.config.SecurityProperties;
import com.portfolio.rag.dto.LoginResponse;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {

    private final SecurityProperties props = new SecurityProperties(
            new SecurityProperties.Jwt("0123456789abcdef0123456789abcdef-test", "test-issuer", Duration.ofHours(1)),
            new SecurityProperties.Users("admin", "x", "analyst", "y"),
            new SecurityProperties.Cors(List.of()));

    @Test
    void issuesTokenThatDecoderAccepts() {
        SecurityConfig config = new SecurityConfig();
        SecretKey key = config.jwtSigningKey(props);
        JwtTokenService service = new JwtTokenService(config.jwtEncoder(key), props, Clock.systemUTC());
        JwtDecoder decoder = config.jwtDecoder(key, props);

        LoginResponse response = service.issueToken(new UsernamePasswordAuthenticationToken("admin", null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"))));

        Jwt jwt = decoder.decode(response.accessToken());
        assertThat(jwt.getSubject()).isEqualTo("admin");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ADMIN", "USER");
        assertThat(response.expiresIn()).isEqualTo(3600);
    }

    @Test
    void rejectsTokenSignedWithDifferentKey() {
        SecurityConfig config = new SecurityConfig();
        SecretKey key = config.jwtSigningKey(props);
        SecretKey other = config.jwtSigningKey(new SecurityProperties(
                new SecurityProperties.Jwt("", "test-issuer", Duration.ofHours(1)), props.users(), props.cors()));
        String token = new JwtTokenService(config.jwtEncoder(other), props, Clock.systemUTC())
                .issueToken(new UsernamePasswordAuthenticationToken("x", null, List.of())).accessToken();
        assertThatThrownBy(() -> config.jwtDecoder(key, props).decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsShortSecret() {
        SecurityProperties weak = new SecurityProperties(new SecurityProperties.Jwt("short", "i", Duration.ofHours(1)),
                props.users(), props.cors());
        assertThatThrownBy(() -> new SecurityConfig().jwtSigningKey(weak)).isInstanceOf(IllegalStateException.class);
    }
}
