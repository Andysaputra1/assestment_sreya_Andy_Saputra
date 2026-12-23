package com.manajemenaset.auth;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AuthService auth;
    private final RevokedTokens revokedTokens;

    AuthController(AuthService auth, RevokedTokens revokedTokens) {
        this.auth = auth;
        this.revokedTokens = revokedTokens;
    }

    record LoginRequest(@NotBlank @Size(max = 255) String username, @NotBlank String password) {}
    record LoginResponse(String token) {}
    record CurrentUser(long id, String username, String role) {}

    @PostMapping("/login")
    LoginResponse login(@Valid @RequestBody LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password melebihi batas BCrypt");
        }
        return new LoginResponse(auth.login(request.username(), request.password()));
    }

    @GetMapping("/me")
    CurrentUser me(@AuthenticationPrincipal Jwt token) {
        return new CurrentUser(Long.parseLong(token.getSubject()),
                token.getClaimAsString("username"), token.getClaimAsString("role"));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@AuthenticationPrincipal Jwt token) {
        revokedTokens.revoke(token);
    }
}
