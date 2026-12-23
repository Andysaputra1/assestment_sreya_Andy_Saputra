package com.manajemenaset.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.manajemenaset.user.User;
import com.manajemenaset.user.UserRepository;

@Service
class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final Duration ttl;
    private final String dummyHash;

    AuthService(UserRepository users, PasswordEncoder passwords, JwtEncoder encoder, @Value("${app.jwt.ttl}") Duration ttl) {
        this.users = users;
        this.passwords = passwords;
        this.encoder = encoder;
        this.ttl = ttl;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    String login(String username, String password) {
        var result = users.findByUsername(username);
        String hash = result.map(User::passwordHash).orElse(dummyHash);
        if (!passwords.matches(password, hash) || result.isEmpty()) {
            throw new BadCredentialsException("Username atau password salah");
        }

        User user = result.get();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .subject(Long.toString(user.id()))
                .claim("username", user.username())
                .claim("role", user.role().value())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .build();
        return encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    }
}
