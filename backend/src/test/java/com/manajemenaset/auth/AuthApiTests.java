package com.manajemenaset.auth;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import com.manajemenaset.user.Role;
import com.manajemenaset.user.User;
import com.manajemenaset.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(AuthApiTests.RoleEndpoints.class)
class AuthApiTests {

    @TestComponent
    @RestController
    static class RoleEndpoints {
        @GetMapping({"/api/admin/test", "/api/user/test"})
        String restricted() {
            return "ok";
        }
    }

    @MockitoBean UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtDecoder decoder;
    @Autowired JwtEncoder encoder;
    @Autowired ObjectMapper json;
    MockMvc mvc;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context, @Autowired FilterChainProxy security) {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
    }

    private String login(Role role) throws Exception {
        String username = role.value();
        when(users.findByUsername(username)).thenReturn(Optional.of(
                new User(7, username, passwords.encode("test-password"), role)));
        String body = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"test-password"}
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("token").asString();
    }

    @Test
    void loginIssuesOneDayTokenAndMeReturnsOnlyPublicIdentity() throws Exception {
        String token = login(Role.USER);
        Jwt jwt = decoder.decode(token);
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofHours(24));
        assertThat(jwt.getClaims()).doesNotContainKeys("password", "password_hash", "passwordHash");
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.username").value("user"))
                .andExpect(jsonPath("$.role").value("user"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void loginRejectsInvalidInputAndCredentials() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content("""
                                {"username":" ","password":"abc"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Data permintaan tidak valid"));
        when(users.findByUsername("admin")).thenReturn(Optional.of(
                new User(1, "admin", passwords.encode("test-password"), Role.ADMIN)));
        for (String username : new String[]{"admin", "missing"}) {
            mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                            .content("""
                                    {"username":"%s","password":"wrong"}
                                    """.formatted(username)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Username atau password salah"));
        }
    }

    @Test
    void malformedJsonAndOversizedPasswordsReturnSafeValidationErrors() throws Exception {
        for (String body : new String[]{"{", """
                {"username":"admin","password":"%s"}
                """.formatted("x".repeat(73))}) {
            mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                    .andExpect(jsonPath("$.message").value("Data permintaan tidak valid"));
        }
    }

    @Test
    void repositoryFailuresReturnOnlyThePublicMessage() throws Exception {
        assertLoginFailure(new CannotGetJdbcConnectionException("private connection details"),
                503, "Database sedang tidak tersedia");
        assertLoginFailure(new BadSqlGrammarException("login", "private SQL details", new SQLException()),
                500, "Terjadi kesalahan server");
        assertLoginFailure(new DuplicateKeyException("private key value"), 409, "Data sudah ada");
    }

    private void assertLoginFailure(RuntimeException failure, int statusCode, String message) throws Exception {
        doThrow(failure).when(users).findByUsername("user");
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content("""
                                {"username":"user","password":"test-password"}
                                """))
                .andExpect(status().is(statusCode))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(content().string("{\"message\":\"" + message + "\"}"));
    }

    @Test
    void missingRouteWithinAuthorizedNamespaceReturnsJson() throws Exception {
        mvc.perform(get("/api/user/missing").header(AUTHORIZATION, "Bearer " + login(Role.USER)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Data tidak ditemukan"));
    }

    @Test
    void protectedRoutesRejectMissingAndExpiredTokens() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.message").value("Token diperlukan atau tidak valid"));
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("7").id("expired")
                .claim("role", "admin").issuedAt(Instant.now().minusSeconds(100))
                .expiresAt(Instant.now().minusSeconds(5)).build();
        String expired = encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
        mvc.perform(get("/api/admin/test").header(AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                .andExpect(jsonPath("$.message").value("Token diperlukan atau tidak valid"));
    }

    @Test
    void eachRoleCanOnlyAccessItsOwnRoutes() throws Exception {
        String user = "Bearer " + login(Role.USER);
        String admin = "Bearer " + login(Role.ADMIN);
        mvc.perform(get("/api/admin/test").header(AUTHORIZATION, user))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Anda tidak memiliki hak akses"));
        mvc.perform(get("/api/admin/test").header(AUTHORIZATION, admin)).andExpect(status().isOk());
        mvc.perform(get("/api/user/test").header(AUTHORIZATION, user)).andExpect(status().isOk());
        mvc.perform(get("/api/user/test").header(AUTHORIZATION, admin)).andExpect(status().isForbidden());
    }

    @Test
    void logoutRevokesOnlyThePresentedToken() throws Exception {
        String first = "Bearer " + login(Role.USER);
        String second = "Bearer " + login(Role.USER);
        mvc.perform(post("/api/auth/logout").header(AUTHORIZATION, first)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, first)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, second)).andExpect(status().isOk());
    }
}
