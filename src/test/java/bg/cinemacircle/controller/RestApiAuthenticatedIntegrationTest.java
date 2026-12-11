package bg.cinemacircle.controller;

import bg.cinemacircle.integration.TestDatabaseInitializer;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.UserRepository;
import bg.cinemacircle.security.JwtService;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ContextConfiguration(initializers = TestDatabaseInitializer.class)
@Transactional
public class RestApiAuthenticatedIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    private AppUser user;
    private AppUser admin;

    private String userToken;
    private String adminToken;

    private static final String TEST_PASSWORD =
            "IntegrationTest123!";

    @BeforeEach
    void setUp() {

        String database = jdbc.queryForObject(
                "SELECT current_database()",
                String.class
        );

        if (!"cinemacircle_test".equals(database)) {
            throw new IllegalStateException(
                    "Tests must use cinemacircle_test, not "
                            + database
            );
        }

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();

        user = createUser("user", Role.USER, true);

        admin = createUser("admin", Role.ADMIN, true);

        userToken = jwtService
                .issueToken(user.getId())
                .getAccessToken();

        adminToken = jwtService
                .issueToken(admin.getId())
                .getAccessToken();
    }

    // Create a unique test user

    private AppUser createUser(
            String prefix,
            Role role,
            boolean enabled
    ) {

        String uniqueName = prefix + "_" +
                UUID.randomUUID()
                        .toString()
                        .replace("-", "");

        AppUser account = new AppUser();

        account.setUsername(uniqueName);

        account.setEmail(
                uniqueName + "@example.test"
        );

        account.setPasswordHash(
                passwordEncoder.encode(TEST_PASSWORD)
        );

        account.setRole(role);

        account.setEnabled(enabled);

        return userRepository.saveAndFlush(account);
    }

    // Build Authorization header

    private String bearer(String token) {
        return "Bearer " + token;
    }

    // Common ApiError response validation

    private ResultMatcher apiError(
            int expectedStatus,
            String expectedError,
            String expectedMessage
    ) {

        return result -> {

            status()
                    .is(expectedStatus)
                    .match(result);

            content()
                    .contentTypeCompatibleWith(
                            MediaType.APPLICATION_JSON
                    )
                    .match(result);

            jsonPath("$.status")
                    .value(expectedStatus)
                    .match(result);

            jsonPath("$.error")
                    .value(expectedError)
                    .match(result);

            jsonPath("$.message")
                    .value(expectedMessage)
                    .match(result);

            jsonPath("$.path")
                    .value(
                            result.getRequest()
                                    .getRequestURI()
                    )
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isMap()
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isEmpty()
                    .match(result);
        };
    }

    // HTTP 403 - Access denied

    private ResultMatcher forbiddenError() {

        return apiError(
                403,
                "Forbidden",
                "Access denied"
        );
    }

    // HTTP 401 - Authentication required

    private ResultMatcher unauthorizedError() {

        return result -> {

            apiError(
                    401,
                    "Unauthorized",
                    "Authentication required"
            ).match(result);

            header().string(
                    "WWW-Authenticate",
                    "Bearer"
            ).match(result);
        };
    }

    // HTTP 401 - Invalid login credentials

    private ResultMatcher invalidCredentialsError() {

        return apiError(
                401,
                "Unauthorized",
                "Invalid credentials"
        );
    }

    // Build login request

    private String loginJson(AppUser account) {

        return """
                {
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(
                account.getEmail(),
                TEST_PASSWORD
        );
    }

    // Generate an expired JWT

    private String expiredToken(Long userId) {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("cinemacircle")
                .subject(userId.toString())
                .issuedAt(now.minusSeconds(7200))
                .expiresAt(now.minusSeconds(3600))
                .build();

        JwsHeader header =
                JwsHeader.with(MacAlgorithm.HS256)
                        .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(
                        header,
                        claims
                )
        ).getTokenValue();
    }

    // Test 1: Valid USER token

    @Test
    void userShouldAccessOwnProfile()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.id")
                                .value(user.getId())
                )

                .andExpect(
                        jsonPath("$.username")
                                .value(user.getUsername())
                )

                .andExpect(
                        jsonPath("$.email")
                                .value(user.getEmail())
                )

                .andExpect(
                        jsonPath("$.role").value("USER")
                )

                .andExpect(
                        jsonPath("$.enabled").value(true)
                )

                .andExpect(
                        jsonPath("$.passwordHash")
                                .doesNotExist()
                );
    }

    // Test 2: Valid ADMIN token

    @Test
    void adminShouldAccessOwnProfile()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.id")
                                .value(admin.getId())
                )

                .andExpect(
                        jsonPath("$.role").value("ADMIN")
                )

                .andExpect(
                        jsonPath("$.enabled").value(true)
                );
    }

    // Test 3: USER cannot access admin user list

    @Test
    void userShouldNotAccessAdminUsers()
            throws Exception {

        mockMvc.perform(
                        get("/api/admin/users")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(forbiddenError());
    }

    // Test 4: ADMIN can access admin user list

    @Test
    void adminShouldAccessAdminUsers()
            throws Exception {

        mockMvc.perform(
                        get("/api/admin/users")
                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                                .param("page", "0")
                                .param("size", "10")
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$").isArray()
                );
    }

    // Test 5: USER cannot create movies

    @Test
    void userShouldNotCreateMovie()
            throws Exception {

        mockMvc.perform(
                        post("/api/admin/movies")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "title": "Integration movie",
                                            "releaseYear": 2016,
                                            "durationMinutes": 116,
                                            "genreIds": [1]
                                        }
                                        """)
                )
                .andExpect(forbiddenError());
    }

    // Test 6: USER cannot update movies

    @Test
    void userShouldNotUpdateMovie()
            throws Exception {

        mockMvc.perform(
                        put("/api/admin/movies/1")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "title": "Updated movie",
                                            "releaseYear": 2016,
                                            "durationMinutes": 116,
                                            "genreIds": [1]
                                        }
                                        """)
                )
                .andExpect(forbiddenError());
    }

    // Test 7: USER cannot deactivate movies

    @Test
    void userShouldNotDeactivateMovie()
            throws Exception {

        mockMvc.perform(
                        delete("/api/admin/movies/1")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(forbiddenError());
    }

    // Test 8: USER cannot create genres

    @Test
    void userShouldNotCreateGenre()
            throws Exception {

        mockMvc.perform(
                        post("/api/admin/genres")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "name": "integration-genre"
                                        }
                                        """)
                )
                .andExpect(forbiddenError());
    }

    // Test 9: USER cannot update genres

    @Test
    void userShouldNotUpdateGenre()
            throws Exception {

        mockMvc.perform(
                        put("/api/admin/genres/1")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "name": "updated-genre"
                                        }
                                        """)
                )
                .andExpect(forbiddenError());
    }

    // Test 10: USER cannot delete genres

    @Test
    void userShouldNotDeleteGenre()
            throws Exception {

        mockMvc.perform(
                        delete("/api/admin/genres/1")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(forbiddenError());
    }

    // Test 11: USER cannot disable ADMIN

    @Test
    void userShouldNotDisableAdmin()
            throws Exception {

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                admin.getId()
                        )
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "enabled": false
                                        }
                                        """)
                )
                .andExpect(forbiddenError());

        assertTrue(
                userRepository
                        .findById(admin.getId())
                        .orElseThrow()
                        .isEnabled()
        );
    }

    // Test 12: ADMIN disables USER

    @Test
    void adminShouldDisableUser()
            throws Exception {

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                user.getId()
                        )
                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "enabled": false
                                        }
                                        """)
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.id")
                                .value(user.getId())
                )

                .andExpect(
                        jsonPath("$.enabled")
                                .value(false)
                );

        assertFalse(
                userRepository
                        .findById(user.getId())
                        .orElseThrow()
                        .isEnabled()
        );
    }

    // Test 13: Disabled USER cannot use existing JWT

    @Test
    void disabledUserShouldNotAccessProfile()
            throws Exception {

        user.setEnabled(false);

        userRepository.saveAndFlush(user);

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(unauthorizedError());
    }

    // Test 14: Disabled USER cannot log in

    @Test
    void disabledUserShouldNotLogin()
            throws Exception {

        user.setEnabled(false);

        userRepository.saveAndFlush(user);

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(loginJson(user))
                )
                .andExpect(invalidCredentialsError());
    }

    // Test 15: ADMIN re-enables USER

    @Test
    void adminShouldEnableUser()
            throws Exception {

        user.setEnabled(false);

        userRepository.saveAndFlush(user);

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                user.getId()
                        )
                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "enabled": true
                                        }
                                        """)
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.enabled")
                                .value(true)
                );

        assertTrue(
                userRepository
                        .findById(user.getId())
                        .orElseThrow()
                        .isEnabled()
        );
    }

    // Test 16: Existing token works after reactivation

    @Test
    void existingTokenShouldWorkAfterReactivation()
            throws Exception {

        user.setEnabled(false);

        userRepository.saveAndFlush(user);

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(unauthorizedError());

        mockMvc.perform(
                        patch(
                                "/api/admin/users/{userId}/status",
                                user.getId()
                        )
                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "enabled": true
                                        }
                                        """)
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.enabled")
                                .value(true)
                );

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.enabled")
                                .value(true)
                );
    }

    // Test 17: Reject token for nonexistent user

    @Test
    void tokenForNonexistentUserShouldBeRejected()
            throws Exception {

        AppUser temporaryUser =
                createUser(
                        "temporary",
                        Role.USER,
                        true
                );

        String token = jwtService
                .issueToken(temporaryUser.getId())
                .getAccessToken();

        userRepository.delete(temporaryUser);

        userRepository.flush();

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(token)
                                )
                )
                .andExpect(unauthorizedError());
    }

    // Test 18: Reject expired JWT

    @Test
    void expiredTokenShouldBeRejected()
            throws Exception {

        String token =
                expiredToken(user.getId());

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(token)
                                )
                )
                .andExpect(unauthorizedError());
    }

    // Test 19: Reject JWT with modified signature

    @Test
    void modifiedTokenSignatureShouldBeRejected()
            throws Exception {

        String[] parts = userToken.split("\\.");

        String signature = parts[2];

        char replacement =
                signature.charAt(0) == 'A'
                        ? 'B'
                        : 'A';

        String modifiedSignature =
                replacement + signature.substring(1);

        String modifiedToken =
                parts[0] + "." +
                        parts[1] + "." +
                        modifiedSignature;

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        bearer(modifiedToken)
                                )
                )
                .andExpect(unauthorizedError());
    }

    // Test 20: USER can access own watchlist

    @Test
    void userShouldAccessOwnWatchlist()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me/watchlist")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(status().isOk())

                .andExpect(
                        content().json("[]")
                );
    }

    // Test 21: USER can access own watched history

    @Test
    void userShouldAccessOwnWatchedHistory()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me/watched")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(status().isOk())

                .andExpect(
                        content().json("[]")
                );
    }

    // Test 22: USER can access own favorites

    @Test
    void userShouldAccessOwnFavorites()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me/favorites")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(status().isOk())

                .andExpect(
                        content().json("[]")
                );
    }

    // Test 23: USER can access own reviews

    @Test
    void userShouldAccessOwnReviews()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me/reviews")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(status().isOk())

                .andExpect(
                        content().json("[]")
                );
    }

    // Test 24: ADMIN can access personal endpoints

    @Test
    void adminShouldAccessPersonalEndpoints()
            throws Exception {

        String[] paths = {
                "/api/users/me/watchlist",
                "/api/users/me/watched",
                "/api/users/me/favorites",
                "/api/users/me/reviews"
        };

        for (String path : paths) {

            mockMvc.perform(
                            get(path)
                                    .header(
                                            "Authorization",
                                            bearer(adminToken)
                                    )
                    )
                    .andExpect(status().isOk())

                    .andExpect(
                            content().json("[]")
                    );
        }
    }

    // Test 25: Role change takes effect with existing JWT

    @Test
    void existingTokenShouldUseUpdatedRole()
            throws Exception {

        mockMvc.perform(
                        get("/api/admin/users")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(forbiddenError());

        user.setRole(Role.ADMIN);

        userRepository.saveAndFlush(user);

        mockMvc.perform(
                        get("/api/admin/users")
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(status().isOk());
    }

    // Test 26: Removing ADMIN role takes effect immediately

    @Test
    void existingAdminTokenShouldLoseAdminAccess()
            throws Exception {

        mockMvc.perform(
                        get("/api/admin/users")
                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                )
                .andExpect(status().isOk());

        admin.setRole(Role.USER);

        userRepository.saveAndFlush(admin);

        mockMvc.perform(
                        get("/api/admin/users")
                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                )
                .andExpect(forbiddenError());
    }

    // Test 27: Enabled USER can log in

    @Test
    void enabledUserShouldLoginSuccessfully()
            throws Exception {

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(loginJson(user))
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.accessToken")
                                .isNotEmpty()
                )

                .andExpect(
                        jsonPath("$.tokenType")
                                .value("Bearer")
                )

                .andExpect(
                        jsonPath("$.expiresIn")
                                .value(3600)
                );
    }

    // Test 28: Enabled ADMIN can log in

    @Test
    void enabledAdminShouldLoginSuccessfully()
            throws Exception {

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(loginJson(admin))
                )
                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.accessToken")
                                .isNotEmpty()
                )

                .andExpect(
                        jsonPath("$.tokenType")
                                .value("Bearer")
                );
    }
}
