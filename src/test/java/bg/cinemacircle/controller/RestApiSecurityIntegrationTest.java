package bg.cinemacircle.controller;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import bg.cinemacircle.integration.TestDatabaseInitializer;
import org.springframework.test.context.ContextConfiguration;

import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@ContextConfiguration(initializers = TestDatabaseInitializer.class)
public class RestApiSecurityIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mockMvc;

    private static final Long MOVIE_ID = 1L;
    private static final Long GENRE_ID = 13L;
    private static final Long USER_ID = 3L;
    private static final Long REVIEW_ID = 1L;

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
                .addFilters(springSecurityFilterChain)
                .build();
    }

    private ResultMatcher unauthorizedError() {

        return result -> {

            status().isUnauthorized().match(result);

            header().string(
                    "WWW-Authenticate",
                    "Bearer"
            ).match(result);

            content().contentTypeCompatibleWith(
                    MediaType.APPLICATION_JSON
            ).match(result);

            jsonPath("$.status")
                    .value(401).match(result);

            jsonPath("$.error")
                    .value("Unauthorized").match(result);

            jsonPath("$.message")
                    .value("Authentication required").match(result);

            jsonPath("$.path")
                    .value(result.getRequest().getRequestURI())
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isMap().match(result);

            jsonPath("$.fieldErrors")
                    .isEmpty().match(result);
        };
    }

    private ResultMatcher validationError(String field) {

        return result -> {

            status().isBadRequest().match(result);

            content().contentTypeCompatibleWith(
                    MediaType.APPLICATION_JSON
            ).match(result);

            jsonPath("$.status")
                    .value(400).match(result);

            jsonPath("$.error")
                    .value("Bad Request").match(result);

            jsonPath("$.message")
                    .value("Validation failed").match(result);

            jsonPath("$.path")
                    .value(result.getRequest().getRequestURI())
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isMap().match(result);

            jsonPath("$.fieldErrors." + field)
                    .isNotEmpty().match(result);
        };
    }

    // Test 1: Public genre list

    @Test
    void genresShouldBePublic() throws Exception {
        mockMvc.perform(get("/api/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    // Test 2: Public movie catalog

    @Test
    void moviesShouldBePublic() throws Exception {
        mockMvc.perform(get("/api/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    // Test 3: Public top-rated movies

    @Test
    void topRatedMoviesShouldBePublic() throws Exception {
        mockMvc.perform(get("/api/movies/top-rated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    // Test 4: Public movie search

    @Test
    void movieSearchShouldBePublic() throws Exception {
        mockMvc.perform(get("/api/movies")
                        .param("title", "Arrival")
                        .param("year", "2016"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    // Test 5: Reject invalid public search

    @Test
    void movieSearchShouldRejectInvalidPage()
            throws Exception {

        mockMvc.perform(get("/api/movies")
                        .param("page", "-1"))
                .andExpect(validationError("page"));
    }

    // Test 6: Profile requires authentication

    @Test
    void profileShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(get("/api/users/me"))
                .andExpect(unauthorizedError());
    }

    // Test 7: Profile update requires authentication

    @Test
    void profileUpdateShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "restuser",
                                    "email": "restuser@example.test"
                                }
                                """))
                .andExpect(unauthorizedError());
    }

    // Test 8: Personal ratings require authentication

    @Test
    void myRatingShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        get("/api/movies/{movieId}/ratings/me",
                                MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 9: Setting a rating requires authentication

    @Test
    void setRatingShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        put("/api/movies/{movieId}/ratings/me",
                                MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "score": 8
                                        }
                                        """)
                )
                .andExpect(unauthorizedError());
    }

    // Test 10: Deleting a rating requires authentication

    @Test
    void deleteRatingShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        delete("/api/movies/{movieId}/ratings/me",
                                MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 11: Personal reviews require authentication

    @Test
    void myReviewsShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(get("/api/users/me/reviews"))
                .andExpect(unauthorizedError());
    }

    // Test 12: Creating a review requires authentication

    @Test
    void createReviewShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        post("/api/movies/{movieId}/reviews",
                                MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "An excellent science fiction film."
                                        }
                                        """)
                )
                .andExpect(unauthorizedError());
    }

    // Test 13: Updating a review requires authentication

    @Test
    void updateReviewShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        put("/api/reviews/{reviewId}", REVIEW_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "content": "Updated movie review content."
                                        }
                                        """)
                )
                .andExpect(unauthorizedError());
    }

    // Test 14: Deleting a review requires authentication

    @Test
    void deleteReviewShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        delete("/api/reviews/{reviewId}", REVIEW_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 15: Watchlist requires authentication

    @Test
    void watchlistShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(get("/api/users/me/watchlist"))
                .andExpect(unauthorizedError());
    }

    // Test 16: Adding to watchlist requires authentication

    @Test
    void addToWatchlistShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        put("/api/users/me/watchlist/{movieId}",
                                MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 17: Removing from watchlist requires authentication

    @Test
    void removeFromWatchlistShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        delete("/api/users/me/watchlist/{movieId}",
                                MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 18: Watched history requires authentication

    @Test
    void watchedHistoryShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(get("/api/users/me/watched"))
                .andExpect(unauthorizedError());
    }

    // Test 19: Marking a movie as watched requires authentication

    @Test
    void markAsWatchedShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        put("/api/users/me/watched/{movieId}",
                                MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(unauthorizedError());
    }

    // Test 20: Removing watched movie requires authentication

    @Test
    void removeWatchedShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        delete("/api/users/me/watched/{movieId}",
                                MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 21: Favorites require authentication

    @Test
    void favoritesShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(get("/api/users/me/favorites"))
                .andExpect(unauthorizedError());
    }

    // Test 22: Adding favorite requires authentication

    @Test
    void addFavoriteShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        put("/api/users/me/favorites/{movieId}",
                                MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 23: Removing favorite requires authentication

    @Test
    void removeFavoriteShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        delete("/api/users/me/favorites/{movieId}",
                                MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 24: Creating movies requires authentication

    @Test
    void createMovieShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(post("/api/admin/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Arrival",
                                    "releaseYear": 2016,
                                    "durationMinutes": 116,
                                    "genreIds": [13]
                                }
                                """))
                .andExpect(unauthorizedError());
    }

    // Test 25: Updating movies requires authentication

    @Test
    void updateMovieShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        put("/api/admin/movies/{movieId}", MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "Arrival updated",
                                            "releaseYear": 2016,
                                            "durationMinutes": 116,
                                            "genreIds": [13]
                                        }
                                        """)
                )
                .andExpect(unauthorizedError());
    }

    // Test 26: Deactivating movies requires authentication

    @Test
    void deactivateMovieShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        delete("/api/admin/movies/{movieId}", MOVIE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 27: Creating genres requires authentication

    @Test
    void createGenreShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(post("/api/admin/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "integration-test"
                                }
                                """))
                .andExpect(unauthorizedError());
    }

    // Test 28: Updating genres requires authentication

    @Test
    void updateGenreShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        put("/api/admin/genres/{genreId}", GENRE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "name": "integration-updated"
                                        }
                                        """)
                )
                .andExpect(unauthorizedError());
    }

    // Test 29: Deleting genres requires authentication

    @Test
    void deleteGenreShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        delete("/api/admin/genres/{genreId}", GENRE_ID)
                )
                .andExpect(unauthorizedError());
    }

    // Test 30: Admin user list requires authentication

    @Test
    void adminUsersShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(unauthorizedError());
    }

    // Test 31: Changing user status requires authentication

    @Test
    void userStatusShouldRequireAuthentication()
            throws Exception {

        mockMvc.perform(
                        patch("/api/admin/users/{userId}/status",
                                USER_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "enabled": false
                                        }
                                        """)
                )
                .andExpect(unauthorizedError());
    }

    // Test 32: Reject invalid JWT on profile endpoint

    @Test
    void profileShouldRejectInvalidToken()
            throws Exception {

        mockMvc.perform(get("/api/users/me")
                        .header(
                                "Authorization",
                                "Bearer invalid-token"
                        ))
                .andExpect(unauthorizedError())
                .andExpect(
                        header().string(
                                "WWW-Authenticate",
                                "Bearer"
                        )
                );
    }

    // Test 33: Reject invalid JWT on admin endpoint

    @Test
    void adminEndpointShouldRejectInvalidToken()
            throws Exception {

        mockMvc.perform(get("/api/admin/users")
                        .header(
                                "Authorization",
                                "Bearer invalid-token"
                        ))
                .andExpect(unauthorizedError());
    }

    // Test 34: Reject invalid JWT on watchlist endpoint

    @Test
    void watchlistShouldRejectInvalidToken()
            throws Exception {

        mockMvc.perform(get("/api/users/me/watchlist")
                        .header(
                                "Authorization",
                                "Bearer invalid-token"
                        ))
                .andExpect(unauthorizedError());
    }
}
