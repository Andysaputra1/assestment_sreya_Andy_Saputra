package com.manajemenaset.auth;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.manajemenaset.admin.AdminRepository;
import com.manajemenaset.admin.LoanFilter;
import com.manajemenaset.admin.LoanReviewService;
import com.manajemenaset.admin.PageRequest;
import com.manajemenaset.user.Role;
import com.manajemenaset.user.User;
import com.manajemenaset.user.UserLoanRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
    @MockitoBean UserLoanRepository userLoans;
    @MockitoBean AdminRepository adminQueries;
    @MockitoBean LoanReviewService reviews;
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
    void assetScheduleOnlyExposesBlockedDatesToUsers() throws Exception {
        String path = "/api/user/asset-schedule";
        String user = "Bearer " + login(Role.USER);
        var start = java.time.LocalDate.of(2026, 12, 10);
        when(userLoans.assetSchedule("HP-001")).thenReturn(List.of(
                new UserLoanRepository.BlockedPeriod(start, start.plusDays(2), false)));
        mvc.perform(get(path).param("assetCode", "HP-001")).andExpect(status().isUnauthorized());
        mvc.perform(get(path).param("assetCode", "HP-001").header(AUTHORIZATION, "Bearer " + login(Role.ADMIN)))
                .andExpect(status().isForbidden());
        mvc.perform(get(path).param("assetCode", " ").header(AUTHORIZATION, user))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).param("assetCode", "HP-001").header(AUTHORIZATION, user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].startDate").value("2026-12-10"))
                .andExpect(jsonPath("$[0].endDate").value("2026-12-12"))
                .andExpect(jsonPath("$[0].overdue").value(false))
                .andExpect(jsonPath("$[0].borrowerId").doesNotExist())
                .andExpect(jsonPath("$[0].borrowerName").doesNotExist())
                .andExpect(jsonPath("$[0].borrowerPurpose").doesNotExist());
    }

    @Test
    void availableAssetsAcceptsOnlyCompleteValidPeriods() throws Exception {
        String path = "/api/user/list-asset";
        String user = "Bearer " + login(Role.USER);
        var day = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Jakarta"));
        var page = new PageRequest(5, 0, "HP");
        var asset = new UserLoanRepository.AvailableAsset("HP-001", "Ponsel", "Handphone", false, null, null, null);
        var result = new AdminRepository.Page<>(List.of(asset), 1, 5, 0);
        when(userLoans.availableAssets(7, page, null, null, null, "name", "asc")).thenReturn(result);
        when(userLoans.availableAssets(7, page, day, day, null, "name", "asc")).thenReturn(result);
        String query = "?search=HP&limit=5";
        for (String period : List.of("", "&startDate=" + day + "&endDate=" + day)) {
            mvc.perform(get(path + query + period).header(AUTHORIZATION, user))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].assetCode").value("HP-001"))
                    .andExpect(jsonPath("$.total").value(1));
        }
        for (String period : List.of("startDate=" + day, "endDate=" + day, "startDate=bad&endDate=" + day,
                "startDate=" + day.minusDays(1) + "&endDate=" + day,
                "startDate=" + day.plusDays(1) + "&endDate=" + day)) {
            mvc.perform(get(path + "?" + period).header(AUTHORIZATION, user)).andExpect(status().isBadRequest());
        }
        mvc.perform(get(path).header(AUTHORIZATION, "Bearer " + login(Role.ADMIN)))
                .andExpect(status().isForbidden());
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
    void adminCanAddCategoriesAndReceivesTheGeneratedAssetCode() throws Exception {
        String admin = "Bearer " + login(Role.ADMIN);
        String user = "Bearer " + login(Role.USER);
        String categories = "/api/admin/add-category";
        String assets = "/api/admin/add-asset";
        for (String path : List.of(categories, assets)) {
            mvc.perform(post(path)).andExpect(status().isUnauthorized());
            mvc.perform(post(path).header(AUTHORIZATION, user)).andExpect(status().isForbidden());
            mvc.perform(post(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest());
        }
        String category = """
                {"categoryCode":" LT ","name":"Laptop"}
                """;
        String asset = """
                {"categoryId":3,"name":"ThinkPad","status":0}
                """;
        mvc.perform(post(categories).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(category))
                .andExpect(status().isCreated());
        doThrow(new DuplicateKeyException("duplicate")).when(adminQueries).addCategory("LT", "Laptop", 7L);
        mvc.perform(post(categories).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(category))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Kode kategori sudah terpakai."));
        mvc.perform(post(categories).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content("""
                        {"categoryCode":"LT-LITE","name":"Laptop"}
                        """)).andExpect(status().isCreated());
        when(adminQueries.addAsset(3L, "ThinkPad", 0, 7L)).thenReturn(Optional.of("LT-001")).thenReturn(Optional.empty())
                .thenThrow(new DuplicateKeyException("duplicate"));
        mvc.perform(post(assets).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(asset))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.assetCode").value("LT-001"));
        mvc.perform(post(assets).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(asset))
                .andExpect(status().isBadRequest());
        mvc.perform(post(assets).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(asset))
                .andExpect(status().isConflict());
    }

    @Test
    void onlyAdminCanGenerateAssetCodesForExistingCategories() throws Exception {
        String path = "/api/admin/generate-asset-code";
        String admin = "Bearer " + login(Role.ADMIN);
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header(AUTHORIZATION, "Bearer " + login(Role.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(get(path).header(AUTHORIZATION, admin).param("categoryId", "0"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(path).header(AUTHORIZATION, admin).param("categoryId", "99"))
                .andExpect(status().isNotFound());
        when(adminQueries.generateAssetCode(3L)).thenReturn(Optional.of("LT-002"));
        mvc.perform(get(path).header(AUTHORIZATION, admin).param("categoryId", "3"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assetCode").value("LT-002"));
    }

    @Test
    void onlyAdminsCanChangeStatusAndTheTokenIdentifiesTheEditor() throws Exception {
        String path = "/api/admin/update-asset-status";
        String admin = "Bearer " + login(Role.ADMIN);
        String change = """
                {"assetCode":"LT-001","status":0,"updatedBy":123}
                """;
        mvc.perform(patch(path)).andExpect(status().isUnauthorized());
        mvc.perform(patch(path).header(AUTHORIZATION, "Bearer " + login(Role.USER)))
                .andExpect(status().isForbidden());
        when(adminQueries.changeStatus("LT-001", 0, 7L)).thenReturn(true, false);
        mvc.perform(patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(change))
                .andExpect(status().isNoContent());
        mvc.perform(patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(change))
                .andExpect(status().isNotFound());
        mvc.perform(patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content("{\"assetCode\":\"LT-001\",\"status\":2}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminListsRequireAdministratorAndSupportCategorySelection() throws Exception {
        String admin = "Bearer " + login(Role.ADMIN);
        String user = "Bearer " + login(Role.USER);
        var defaults = new PageRequest(10, 0, "");
        when(adminQueries.categories(defaults, "name", "asc")).thenReturn(new AdminRepository.Page<>(
                List.of(new AdminRepository.Category(3, "LT", "Laptop", 1, null, 7L, null)), 1, 10, 0));
        when(adminQueries.assets(defaults, null, null, null, "name", "asc"))
                .thenReturn(new AdminRepository.Page<>(List.of(), 0, 10, 0));
        when(adminQueries.loans(defaults, new LoanFilter(null, null, null, null, null, null, null)))
                .thenReturn(new AdminRepository.Page<>(List.of(), 0, 10, 0));
        when(adminQueries.loans(defaults, new LoanFilter("PENDING", "Laptop", 3L, "LT/01", 7L, "endDate", "desc")))
                .thenReturn(new AdminRepository.Page<>(List.of(), 0, 10, 0));
        mvc.perform(get("/api/admin/list-loan").param("status", "PENDING").param("assetCode", "LT/01")
                        .param("category", "Laptop").param("categoryId", "3")
                        .param("borrowerId", "7").param("sort", "endDate").param("direction", "desc")
                        .header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        when(adminQueries.loanBorrowers()).thenReturn(List.of(new AdminRepository.Borrower(7, "User Demo", "user")));
        mvc.perform(get("/api/admin/list-loan-borrower").header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].fullName").value("User Demo"));
        when(adminQueries.assets(new PageRequest(5, 10, "Think"), 3L, 1, "BORROWED", "code", "desc"))
                .thenReturn(new AdminRepository.Page<>(
                List.of(new AdminRepository.Asset("LT-01", "ThinkPad", 3, "Laptop", 1, true, false, false, false, null, 7L, null)), 11, 5, 10));

        for (String path : List.of("/api/admin/list-category", "/api/admin/list-asset",
                "/api/admin/list-loan", "/api/admin/list-loan-category", "/api/admin/list-loan-borrower")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header(AUTHORIZATION, user)).andExpect(status().isForbidden());
        }
        for (String path : List.of("/api/admin/list-category", "/api/admin/list-asset", "/api/admin/list-loan")) {
            mvc.perform(get(path).header(AUTHORIZATION, admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.limit").value(10)).andExpect(jsonPath("$.offset").value(0));
        }
        mvc.perform(get("/api/admin/list-category").header(AUTHORIZATION, admin))
                .andExpect(jsonPath("$.data[0].categoryCode").value("LT"))
                .andExpect(jsonPath("$.data[0].updatedBy").value(7))
                .andExpect(jsonPath("$.data[0].assetCount").value(1));
        mvc.perform(get("/api/admin/list-asset?categoryId=3&status=1&limit=5&offset=10")
                        .param("availability", "BORROWED").param("sort", "code").param("direction", "desc")
                        .param("search", " Think ").header(AUTHORIZATION, admin))
                .andExpect(jsonPath("$.total").value(11))
                .andExpect(jsonPath("$.data[0].borrowed").value(true))
                .andExpect(jsonPath("$.data[0].requested").value(false))
                .andExpect(jsonPath("$.data[0].updatedBy").value(7))
                .andExpect(jsonPath("$.data[0].assetCode").value("LT-01"));
    }

    @Test
    void inventoryDetailsAndChangesRequireAdmin() throws Exception {
        String user = "Bearer " + login(Role.USER);
        for (String type : List.of("asset", "category")) {
            for (var request : List.of(get("/api/admin/detail-" + type), put("/api/admin/update-" + type),
                    delete("/api/admin/delete-" + type))) {
                mvc.perform(request).andExpect(status().isUnauthorized());
                mvc.perform(request.header(AUTHORIZATION, user)).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void editAndDeleteUseTheOriginalIdentityAndAuthenticatedAdmin() throws Exception {
        String admin = "Bearer " + login(Role.ADMIN);
        var category = new AdminRepository.Category(3, "LT", "Laptop", 1, null, 7L, null);
        var asset = new AdminRepository.Asset("LT-01", "ThinkPad", 3, "Laptop", 1, false, true, false, false, null, 7L, null);
        when(adminQueries.detailCategory(3L)).thenReturn(Optional.of(category));
        when(adminQueries.detailAsset("LT-01")).thenReturn(Optional.of(asset));
        mvc.perform(get("/api/admin/detail-category?categoryId=3").header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryCode").value("LT"));
        mvc.perform(get("/api/admin/detail-asset?assetCode=LT-01").header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").value(3))
                .andExpect(jsonPath("$.requested").value(true));
        mvc.perform(get("/api/admin/detail-category?categoryId=4").header(AUTHORIZATION, admin))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/detail-asset?assetCode=missing").header(AUTHORIZATION, admin))
                .andExpect(status().isNotFound());
        when(adminQueries.updateCategory(3L, "NB", "Notebook", 7L)).thenReturn(true);
        mvc.perform(put("/api/admin/update-category?categoryId=3").header(AUTHORIZATION, admin)
                        .contentType(APPLICATION_JSON).content("""
                                {"categoryCode":"NB","name":"Notebook"}
                                """)).andExpect(status().isNoContent());
        when(adminQueries.updateAsset("LT-01", 3L, "ThinkPad", 1, 7L)).thenReturn(true);
        mvc.perform(put("/api/admin/update-asset?assetCode=LT-01").header(AUTHORIZATION, admin)
                        .contentType(APPLICATION_JSON).content("""
                                {"categoryId":3,"name":"ThinkPad","status":1}
                                """)).andExpect(status().isNoContent());
        when(adminQueries.deleteCategory(3L, 7L)).thenReturn(false, true);
        when(adminQueries.deleteAsset("LT-01", 7L)).thenReturn(false, true);
        for (String path : List.of("delete-category?categoryId=3", "delete-asset?assetCode=LT-01")) {
            mvc.perform(delete("/api/admin/" + path).header(AUTHORIZATION, admin)).andExpect(status().isConflict());
            mvc.perform(delete("/api/admin/" + path).header(AUTHORIZATION, admin)).andExpect(status().isNoContent());
        }
    }

    @Test
    void cannotDisableBorrowedOrRequestedAssetsThroughEitherEndpoint() throws Exception {
        String admin = "Bearer " + login(Role.ADMIN);
        when(adminQueries.detailCategory(3L)).thenReturn(Optional.of(
                new AdminRepository.Category(3, "LT", "Laptop", 1, null, 7L, null)));
        for (boolean borrowed : List.of(true, false)) {
            var asset = new AdminRepository.Asset("LT-01", "ThinkPad", 3, "Laptop", 1, borrowed, !borrowed, false, false,
                    null, 7L, null);
            when(adminQueries.detailAsset("LT-01")).thenReturn(Optional.of(asset));
            mvc.perform(patch("/api/admin/update-asset-status").header(AUTHORIZATION, admin)
                            .contentType(APPLICATION_JSON).content("""
                                    {"assetCode":"LT-01","status":0}
                                    """)).andExpect(status().isConflict());
            mvc.perform(put("/api/admin/update-asset?assetCode=LT-01").header(AUTHORIZATION, admin)
                            .contentType(APPLICATION_JSON).content("""
                                    {"assetCode":"NEW","categoryId":3,"name":"ThinkPad","status":0}
                                    """)).andExpect(status().isConflict());
        }
    }

    @Test
    void onlyBorrowersCanCancelTheirOwnPendingRequests() throws Exception {
        String path = "/api/user/cancel-loan";
        String user = "Bearer " + login(Role.USER);
        mvc.perform(patch(path)).andExpect(status().isUnauthorized());
        mvc.perform(patch(path).header(AUTHORIZATION, "Bearer " + login(Role.ADMIN)))
                .andExpect(status().isForbidden());
        mvc.perform(patch(path).header(AUTHORIZATION, user).contentType(APPLICATION_JSON).content("{\"loanId\":0}"))
                .andExpect(status().isBadRequest());
        var request = patch(path).header(AUTHORIZATION, user).contentType(APPLICATION_JSON)
                .content("{\"loanId\":1,\"borrowerId\":99}");
        when(userLoans.cancelLoan(7, 1)).thenReturn(UserLoanRepository.Result.SAVED,
                UserLoanRepository.Result.UNAVAILABLE, UserLoanRepository.Result.NOT_FOUND);
        mvc.perform(request).andExpect(status().isNoContent());
        mvc.perform(request).andExpect(status().isConflict());
        mvc.perform(request).andExpect(status().isNotFound());
    }

    @Test
    void onlyBorrowersCanReceiveTheirOwnActiveLoansOnce() throws Exception {
        String path = "/api/user/receive-loan";
        String user = "Bearer " + login(Role.USER);
        String admin = "Bearer " + login(Role.ADMIN);
        mvc.perform(patch(path)).andExpect(status().isUnauthorized());
        mvc.perform(patch(path).header(AUTHORIZATION, admin)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/user/return-loan").header(AUTHORIZATION, user)).andExpect(status().isNotFound());
        mvc.perform(patch(path).header(AUTHORIZATION, user).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        var request = patch(path).header(AUTHORIZATION, user).contentType(APPLICATION_JSON)
                .content("{\"loanId\":1,\"borrowerId\":99}");
        when(userLoans.receiveLoan(7, 1)).thenReturn(UserLoanRepository.Result.SAVED,
                UserLoanRepository.Result.UNAVAILABLE, UserLoanRepository.Result.NOT_FOUND);
        mvc.perform(request).andExpect(status().isNoContent());
        mvc.perform(request).andExpect(status().isConflict());
        mvc.perform(request).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminsCanReturnAReceivedLoanOnce() throws Exception {
        String path = "/api/admin/return-loan";
        String admin = "Bearer " + login(Role.ADMIN);
        mvc.perform(patch(path)).andExpect(status().isUnauthorized());
        mvc.perform(patch(path).header(AUTHORIZATION, "Bearer " + login(Role.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        var request = patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                .content("{\"loanId\":1}");
        when(adminQueries.returnLoan(1)).thenReturn(true, false);
        when(adminQueries.loanExists(1)).thenReturn(true, false);
        mvc.perform(request).andExpect(status().isNoContent());
        mvc.perform(request).andExpect(status().isConflict());
        mvc.perform(request).andExpect(status().isNotFound());
    }

    @Test
    void userCanBrowseAvailableCategoriesAndSortTheirAssets() throws Exception {
        String user = "Bearer " + login(Role.USER);
        String admin = "Bearer " + login(Role.ADMIN);
        var page = new PageRequest(10, 0, "");
        var category = new UserLoanRepository.AvailableCategory(2, "HP", "Handphone", 1);
        var categories = new AdminRepository.Page<>(List.of(category), 1, 10, 0);
        when(userLoans.availableCategories(7, page, null, null, null, "assetCount", "desc")).thenReturn(categories);
        when(userLoans.availableCategories(7, new PageRequest(1, 0, ""), null, null, 2L, "name", "asc"))
                .thenReturn(categories);
        var asset = new UserLoanRepository.AvailableAsset("HP-001", "Ponsel", "Handphone", true, null, null, null);
        var approved = new UserLoanRepository.AvailableAsset("HP-002", "Ponsel 2", "Handphone", false,
                42L, java.time.LocalDate.of(2026, 12, 23), null);
        when(userLoans.availableAssets(7, page, null, null, 2L, "code", "asc"))
                .thenReturn(new AdminRepository.Page<>(List.of(asset, approved), 2, 10, 0));
        mvc.perform(get("/api/user/list-category?sort=assetCount&direction=desc").header(AUTHORIZATION, user))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].assetCount").value(1));
        mvc.perform(get("/api/user/detail-category?categoryId=2").header(AUTHORIZATION, user))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryCode").value("HP"));
        mvc.perform(get("/api/user/list-asset?categoryId=2&sort=code&borrowerId=99").header(AUTHORIZATION, user))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].assetCode").value("HP-001"))
                .andExpect(jsonPath("$.data[0].requested").value(true))
                .andExpect(jsonPath("$.data[1].loanId").value(42))
                .andExpect(jsonPath("$.data[1].startDate").value("2026-12-23"))
                .andExpect(jsonPath("$.data[1].receivedAt").isEmpty())
                .andExpect(jsonPath("$.data[0].borrowerId").doesNotExist());
        for (String path : List.of("list-category", "detail-category?categoryId=2")) {
            mvc.perform(get("/api/user/" + path).header(AUTHORIZATION, admin)).andExpect(status().isForbidden());
        }
        for (String path : List.of("list-category?sort=invalid", "list-asset?sort=assetCount",
                "list-asset?categoryId=0", "detail-category?categoryId=-1", "list-category?direction=invalid")) {
            mvc.perform(get("/api/user/" + path).header(AUTHORIZATION, user)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void loanStageFiltersRespectBorrowerScope() throws Exception {
        String user = "Bearer " + login(Role.USER);
        String admin = "Bearer " + login(Role.ADMIN);
        var page = new PageRequest(10, 0, "");
        for (String status : List.of("APPROVED", "SCHEDULED", "AWAITING_RECEIPT", "BORROWED")) {
            when(adminQueries.loans(page, new LoanFilter(status, null, null, null, 7L, null, null)))
                    .thenReturn(new AdminRepository.Page<>(List.of(), 1, 10, 0));
            when(adminQueries.loans(page, new LoanFilter(status, null, null, null, null, null, null)))
                    .thenReturn(new AdminRepository.Page<>(List.of(), 2, 10, 0));
            mvc.perform(get("/api/user/list-loan?status=" + status + "&borrowerId=99").header(AUTHORIZATION, user))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
            mvc.perform(get("/api/admin/list-loan?status=" + status).header(AUTHORIZATION, admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
        }
    }

    @Test
    void userListsAndRequestsLoansWithIdentityFromToken() throws Exception {
        String user = "Bearer " + login(Role.USER);
        var page = new PageRequest(10, 0, "");
        when(adminQueries.loans(page, new LoanFilter(null, null, null, null, 7L, null, null)))
                .thenReturn(new AdminRepository.Page<>(List.of(), 0, 10, 0));
        mvc.perform(get("/api/user/list-loan?borrowerId=99").header(AUTHORIZATION, user))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        var day = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Jakarta")).plusDays(1);
        when(userLoans.requestLoan(7, "HP-001", day, day, "Demo")).thenReturn(
                UserLoanRepository.Result.SAVED, UserLoanRepository.Result.UNAVAILABLE);
        String body = """
                {"assetCode":"HP-001","startDate":"%s","endDate":"%s","borrowerPurpose":" Demo ","borrowerId":99}
                """;
        String path = "/api/user/add-loan";
        var request = post(path).header(AUTHORIZATION, user).contentType(APPLICATION_JSON)
                .content(body.formatted(day, day));
        mvc.perform(request).andExpect(status().isCreated());
        mvc.perform(request).andExpect(status().isConflict());
        mvc.perform(post(path).header(AUTHORIZATION, user).contentType(APPLICATION_JSON)
                .content(body.formatted(day, day.minusDays(1)))).andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminsCanReviewPendingLoans() throws Exception {
        String path = "/api/admin/review-loan";
        String admin = "Bearer " + login(Role.ADMIN);
        mvc.perform(patch(path)).andExpect(status().isUnauthorized());
        mvc.perform(patch(path).header(AUTHORIZATION, "Bearer " + login(Role.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                .content("""
                        {"loanId":12,"decision":"RETURNED"}
                        """)).andExpect(status().isBadRequest());
        when(reviews.review(12, LoanReviewService.Decision.APPROVED, "OK", 7))
                .thenReturn(LoanReviewService.Result.SAVED, LoanReviewService.Result.ALREADY_REVIEWED);
        var approval = patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                .content("""
                        {"loanId":12,"decision":"APPROVED","adminNote":"OK"}
                        """);
        mvc.perform(approval).andExpect(status().isNoContent());
        mvc.perform(approval).andExpect(status().isConflict());
        when(reviews.review(13, LoanReviewService.Decision.REJECTED, null, 7))
                .thenReturn(LoanReviewService.Result.SAVED);
        mvc.perform(patch(path).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                .content("""
                        {"loanId":13,"decision":"REJECTED"}
                        """)).andExpect(status().isNoContent());
    }

    @Test
    void assetHistoryRequiresAdminAndAnExactAssetCode() throws Exception {
        String path = "/api/admin/list-asset-history";
        String admin = "Bearer " + login(Role.ADMIN);
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header(AUTHORIZATION, "Bearer " + login(Role.USER)))
                .andExpect(status().isForbidden());
        mvc.perform(get(path).header(AUTHORIZATION, admin)).andExpect(status().isBadRequest());
        mvc.perform(get(path).param("assetCode", " ").header(AUTHORIZATION, admin))
                .andExpect(status().isBadRequest());
        when(adminQueries.assetHistory(new PageRequest(5, 0, ""), "LT/01"))
                .thenReturn(new AdminRepository.Page<>(List.of(), 0, 5, 0));
        mvc.perform(get(path).header(AUTHORIZATION, admin).param("assetCode", "LT/01").param("limit", "5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.limit").value(5));
    }

    @Test
    void invalidAdminPagingAndFiltersReturnBadRequest() throws Exception {
        String admin = "Bearer " + login(Role.ADMIN);
        for (String path : List.of("list-asset?categoryId=0", "list-category?limit=0", "list-asset?limit=101",
                "list-loan?offset=-1", "list-asset?limit=bad", "list-asset?status=2", "list-loan?status=INVALID",
                "list-loan?categoryId=0", "list-loan?borrowerId=0", "list-loan?sort=other", "list-loan?direction=other",
                "list-asset?sort=status", "list-asset?sort=availability", "list-asset?direction=other",
                "list-asset?availability=other", "list-category?sort=other",
                "list-category?direction=other", "list-category?search=" + "x".repeat(256))) {
            mvc.perform(get("/api/admin/" + path).header(AUTHORIZATION, admin))
                    .andExpect(status().isBadRequest());
        }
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
