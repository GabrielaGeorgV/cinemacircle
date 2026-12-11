package bg.cinemacircle.security;

import bg.cinemacircle.integration.TestDatabaseInitializer;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ContextConfiguration(initializers = TestDatabaseInitializer.class)
public class SecurityIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilterChain;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        String database = jdbc.queryForObject(
                "SELECT current_database()",
                String.class
        );

        if (!"cinemacircle_test".equals(database)) {
            throw new IllegalStateException(
                    "Tests must use cinemacircle_test, not " + database
            );
        }

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .addFilters(securityFilterChain)
                .build();
    }

    // Test 1: Public health endpoint

    @Test
    void shouldAllowPublicHealthEndpoint()
            throws Exception {

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.status").value("UP")
                );
    }

    // Test 2: Public OpenAPI endpoint

    @Test
    void shouldAllowPublicOpenApiEndpoint()
            throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    // Test 3: Missing JWT token

    @Test
    void shouldRejectRequestWithoutToken()
            throws Exception {

        mockMvc.perform(get("/api/users/me"))

                .andExpect(status().isUnauthorized())

                .andExpect(
                        header().string(
                                "WWW-Authenticate",
                                "Bearer"
                        )
                )

                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON
                        )
                )

                .andExpect(
                        jsonPath("$.status").value(401)
                )

                .andExpect(
                        jsonPath("$.error").value("Unauthorized")
                )

                .andExpect(
                        jsonPath("$.message")
                                .value("Authentication required")
                )

                .andExpect(
                        jsonPath("$.path")
                                .value("/api/users/me")
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    // Test 4: Invalid JWT token

    @Test
    void shouldRejectInvalidToken()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me")
                                .header(
                                        "Authorization",
                                        "Bearer invalid-token"
                                )
                )

                .andExpect(status().isUnauthorized())

                .andExpect(
                        header().string(
                                "WWW-Authenticate",
                                "Bearer"
                        )
                )

                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON
                        )
                )

                .andExpect(
                        jsonPath("$.status").value(401)
                )

                .andExpect(
                        jsonPath("$.error").value("Unauthorized")
                )

                .andExpect(
                        jsonPath("$.message")
                                .value("Authentication required")
                )

                .andExpect(
                        jsonPath("$.path")
                                .value("/api/users/me")
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    // Test 5: Anonymous administrative request

    @Test
    void shouldRejectAnonymousAdminRequest()
            throws Exception {

        mockMvc.perform(get("/api/admin/users"))

                .andExpect(status().isUnauthorized())

                .andExpect(
                        header().string(
                                "WWW-Authenticate",
                                "Bearer"
                        )
                )

                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON
                        )
                )

                .andExpect(
                        jsonPath("$.status").value(401)
                )

                .andExpect(
                        jsonPath("$.error").value("Unauthorized")
                )

                .andExpect(
                        jsonPath("$.message")
                                .value("Authentication required")
                )

                .andExpect(
                        jsonPath("$.path")
                                .value("/api/admin/users")
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    // Test 6: Public registration with invalid DTO

    @Test
    void shouldAllowPublicRegistrationEndpoint()
            throws Exception {

        String invalidRequest = """
                {
                    "username": "",
                    "email": "invalid-email",
                    "password": "123"
                }
                """;

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(invalidRequest)
                )

                .andExpect(status().isBadRequest())

                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON
                        )
                )

                .andExpect(
                        jsonPath("$.status").value(400)
                )

                .andExpect(
                        jsonPath("$.error").value("Bad Request")
                )

                .andExpect(
                        jsonPath("$.message")
                                .value("Validation failed")
                )

                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )

                .andExpect(
                        jsonPath("$.fieldErrors.username")
                                .isNotEmpty()
                )

                .andExpect(
                        jsonPath("$.fieldErrors.email")
                                .isNotEmpty()
                )

                .andExpect(
                        jsonPath("$.fieldErrors.password")
                                .isNotEmpty()
                );
    }

    // Test 7: Public login with invalid DTO

    @Test
    void shouldAllowPublicLoginEndpoint()
            throws Exception {

        String invalidRequest = """
                {
                    "email": "invalid-email",
                    "password": ""
                }
                """;

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(invalidRequest)
                )

                .andExpect(status().isBadRequest())

                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON
                        )
                )

                .andExpect(
                        jsonPath("$.status").value(400)
                )

                .andExpect(
                        jsonPath("$.error").value("Bad Request")
                )

                .andExpect(
                        jsonPath("$.message")
                                .value("Validation failed")
                )

                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/login")
                )

                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )

                .andExpect(
                        jsonPath("$.fieldErrors.email")
                                .isNotEmpty()
                )

                .andExpect(
                        jsonPath("$.fieldErrors.password")
                                .isNotEmpty()
                );
    }
}