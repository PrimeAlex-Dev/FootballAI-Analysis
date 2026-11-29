package com.alexstudio.ai.user.config;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import com.alexstudio.ai.user.entity.UserAccount;
import com.alexstudio.ai.user.entity.UserStatus;
import com.alexstudio.ai.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Configuration
public class AuthSecurityConfiguration {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecretKey jwtKey(@Value("${app.auth.jwt-secret}") String secret) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 UTF-8 bytes");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey key, UserRepository users, @Value("${app.auth.issuer}") String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(token -> {
            Instant now = Instant.now();
            if (!issuer.equals(token.getIssuer() == null ? null : token.getIssuer().toString())
                    || token.getExpiresAt() == null || !token.getExpiresAt().isAfter(now) || token.getIssuedAt() == null
                    || token.getIssuedAt().isAfter(now.plusSeconds(30))
                    || !token.getAudience().contains("football-ai-api")) {
                return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
                        .failure(new org.springframework.security.oauth2.core.OAuth2Error("invalid_token"));
            }
            try {
                Long id = Long.valueOf(token.getSubject());
                UserAccount user = users.findById(id).orElse(null);
                if (user == null || user.getStatus() != UserStatus.ACTIVE
                        || !user.getUpdatedAt().toString().equals(token.getClaimAsString("userVersion"))) {
                    return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
                            .failure(new org.springframework.security.oauth2.core.OAuth2Error("invalid_token"));
                }
                return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success();
            } catch (RuntimeException exception) {
                return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
                        .failure(new org.springframework.security.oauth2.core.OAuth2Error("invalid_token"));
            }
        });
        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(UserRepository users) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Long id = Long.valueOf(jwt.getSubject());
            UserAccount user = users.findById(id).orElseThrow(() -> new JwtException("User not found"));
            return java.util.List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        });
        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationConverter converter)
            throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/chat/ws").permitAll().requestMatchers("/api/chat/**")
                        .authenticated().requestMatchers("/api/auth/**", "/api/public/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/competition-seasons").authenticated()
                        .requestMatchers("/api/admin/**", "/api/matches/**", "/api/teams/**", "/api/competitions/**",
                                "/api/seasons/**", "/api/competition-seasons/**", "/api/standings/**",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .hasRole("ADMIN").anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)));
        return http.build();
    }
}
