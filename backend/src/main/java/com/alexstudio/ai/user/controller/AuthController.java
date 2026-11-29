package com.alexstudio.ai.user.controller;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import com.alexstudio.ai.user.dto.UserDtos;
import com.alexstudio.ai.user.config.RegistrationRateLimitFilter;
import com.alexstudio.ai.user.entity.UserAccount;
import com.alexstudio.ai.user.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserService service;
    private final JwtEncoder encoder;
    private final String issuer;

    public AuthController(UserService service, JwtEncoder encoder, @Value("${app.auth.issuer}") String issuer) {
        this.service = service;
        this.encoder = encoder;
        this.issuer = issuer;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDtos.UserResponse register(@Valid @RequestBody UserDtos.Registration request,
            HttpServletRequest servletRequest) {
        return service.register(request,
                (String) servletRequest.getAttribute(RegistrationRateLimitFilter.IP_KEY_ATTRIBUTE));
    }

    @PostMapping("/login")
    public UserDtos.LoginResponse login(@Valid @RequestBody UserDtos.Credentials request) {
        UserAccount user = service.authenticate(request.username(), request.password());
        Instant now = Instant.now();
        Instant expiresAt = now.plus(24, ChronoUnit.HOURS);
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).audience(List.of("football-ai-api"))
                .subject(user.getId().toString()).issuedAt(now).expiresAt(expiresAt)
                .claim("userVersion", user.getUpdatedAt().toString()).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new UserDtos.LoginResponse(token, "Bearer", expiresAt);
    }

    @GetMapping("/me")
    public UserDtos.UserResponse me(Authentication authentication) {
        return service.get(Long.valueOf(authentication.getName()));
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(Authentication authentication, @Valid @RequestBody UserDtos.PasswordChange request) {
        service.changePassword(Long.valueOf(authentication.getName()), request.currentPassword(),
                request.newPassword());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(Authentication authentication) {
        service.logout(Long.valueOf(authentication.getName()));
    }
}
