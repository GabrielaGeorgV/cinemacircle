package bg.cinemacircle.integration;

import bg.cinemacircle.dto.request.GenreRequest;
import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.request.ReviewRequest;
import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.security.JwtService;

import jakarta.servlet.Filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import org.springframework.http.MediaType;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.web.context.WebApplicationContext;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ApiErrorIntegrationTest extends IntegrationTestBase {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter securityFilterChain;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;

    private String userToken;

    private String adminToken;

    private static final String REVIEW_CONTENT =
            "A thoughtful film with an excellent ending.";

    @BeforeEach
    void setUpMockMvc() {

        assertEquals(
                "cinemacircle_test",
                jdbc.queryForObject(
                        "select current_database()",
                        String.class
                )
        );

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .addFilters(securityFilterChain)
                .build();

        userToken = jwtService
                .issueToken(userId)
                .getAccessToken();

        adminToken = jwtService
                .issueToken(adminId)
                .getAccessToken();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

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
                    .value(result.getRequest().getRequestURI())
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isMap()
                    .match(result);
        };
    }

    private ResultMatcher simpleError(
            int expectedStatus,
            String expectedError,
            String expectedMessage
    ) {

        return result -> {

            apiError(
                    expectedStatus,
                    expectedError,
                    expectedMessage
            ).match(result);

            jsonPath("$.fieldErrors")
                    .isEmpty()
                    .match(result);
        };
    }

    private ReviewRequest reviewRequest() {

        ReviewRequest request =
                new ReviewRequest();

        request.setContent(REVIEW_CONTENT);

        return request;
    }

    private Long createTestGenre() {

        GenreRequest request =
                new GenreRequest();

        request.setName("test-api-errors");

        return genreService
                .create(adminId, request)
                .getId();
    }

    private Long createMovieWithGenre(Long genreId) {

        MovieRequest request =
                new MovieRequest();

        request.setTitle("API Error Test Movie");
        request.setReleaseYear(2000);
        request.setDurationMinutes(120);
        request.setGenreIds(Set.of(genreId));

        return movieService
                .create(adminId, request)
                .getId();
    }

    @Test
    void shouldReturnNotFoundForMissingPersonalRating()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/movies/{movieId}/ratings/me",
                                movieId
                        )
                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(simpleError(
                        404,
                        "Not Found",
                        "Rating not found"
                ));
    }

    @Test
    void shouldForbidAdminFromEditingAnotherUsersReview()
            throws Exception {

        Long reviewId = reviewService.create(
                userId,
                movieId,
                reviewRequest()
        ).getId();

        mockMvc.perform(
                        put("/api/reviews/{reviewId}", reviewId)

                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content("""
                                        {
                                            "content": "Attempt to edit another user's review."
                                        }
                                        """)
                )
                .andExpect(simpleError(
                        403,
                        "Forbidden",
                        "Only the author can edit"
                ));

        assertEquals(
                REVIEW_CONTENT,
                reviewService
                        .getMyReviews(userId, 0, 10)
                        .get(0)
                        .getContent()
        );
    }

    @Test
    void shouldRejectWatchedMovieInWatchlist()
            throws Exception {

        watchedService.markAsWatched(
                userId,
                movieId,
                new WatchedRequest()
        );

        mockMvc.perform(
                        put(
                                "/api/users/me/watchlist/{movieId}",
                                movieId
                        )

                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(simpleError(
                        409,
                        "Conflict",
                        "Movie is already watched"
                ));

        assertEquals(
                0,
                watchlistService
                        .getMyWatchlist(userId, 0, 10)
                        .size()
        );

        assertEquals(
                1,
                watchedService
                        .getMyHistory(userId, 0, 10)
                        .size()
        );
    }

    @Test
    void shouldRejectDuplicateProfileEmail()
            throws Exception {

        String originalUsername =
                userService
                        .getProfile(userId)
                        .getUsername();

        String originalEmail =
                userService
                        .getProfile(userId)
                        .getEmail();

        String duplicateEmail =
                userService
                        .getProfile(otherUserId)
                        .getEmail();

        String json = """
                {
                    "username": "%s",
                    "email": "%s"
                }
                """.formatted(
                originalUsername,
                duplicateEmail
        );

        mockMvc.perform(
                        put("/api/users/me")

                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(json)
                )
                .andExpect(simpleError(
                        409,
                        "Conflict",
                        "Email is already used"
                ));

        assertEquals(
                originalEmail,
                userService
                        .getProfile(userId)
                        .getEmail()
        );
    }

    @Test
    void shouldRejectDeletionOfUsedGenre()
            throws Exception {

        Long genreId = createTestGenre();

        createMovieWithGenre(genreId);

        mockMvc.perform(
                        delete(
                                "/api/admin/genres/{genreId}",
                                genreId
                        )

                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                )
                .andExpect(simpleError(
                        409,
                        "Conflict",
                        "Genre is used by a movie"
                ));

        assertEquals(
                true,
                genreRepository.existsById(genreId)
        );
    }

    @Test
    void shouldReturnNotFoundForDeactivatedMovie()
            throws Exception {

        movieService.deactivate(adminId, movieId);

        mockMvc.perform(
                        get("/api/movies/{movieId}", movieId)
                )
                .andExpect(simpleError(
                        404,
                        "Not Found",
                        "Movie not found"
                ));

        assertEquals(
                false,
                movieRepository
                        .findById(movieId)
                        .orElseThrow()
                        .isActive()
        );
    }

    @Test
    void shouldRejectDeletionOfGenreUsedByInactiveMovie()
            throws Exception {

        Long genreId = createTestGenre();

        Long createdMovieId =
                createMovieWithGenre(genreId);

        movieService.deactivate(
                adminId,
                createdMovieId
        );

        mockMvc.perform(
                        delete(
                                "/api/admin/genres/{genreId}",
                                genreId
                        )

                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )
                )
                .andExpect(simpleError(
                        409,
                        "Conflict",
                        "Genre is used by a movie"
                ));

        assertEquals(
                true,
                genreRepository.existsById(genreId)
        );
    }

    @Test
    void shouldRejectDuplicateReview()
            throws Exception {

        String json = """
                {
                    "content": "%s"
                }
                """.formatted(REVIEW_CONTENT);

        mockMvc.perform(
                        post(
                                "/api/movies/{movieId}/reviews",
                                movieId
                        )

                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(json)
                )
                .andExpect(status().isCreated());

        mockMvc.perform(
                        post(
                                "/api/movies/{movieId}/reviews",
                                movieId
                        )

                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(json)
                )
                .andExpect(simpleError(
                        409,
                        "Conflict",
                        "Review already exists"
                ));

        assertEquals(
                1,
                reviewService
                        .getMyReviews(userId, 0, 10)
                        .size()
        );
    }

    @Test
    void shouldRejectNonPositiveMovieId()
            throws Exception {

        mockMvc.perform(
                        get("/api/movies/0")
                )
                .andExpect(simpleError(
                        400,
                        "Bad Request",
                        "Id must be positive"
                ));
    }

    @Test
    void shouldRejectMalformedPosterUrl()
            throws Exception {

        Long genreId = createTestGenre();

        String json = """
                {
                    "title": "Invalid Poster Movie",
                    "releaseYear": 2000,
                    "durationMinutes": 120,
                    "posterUrl": "https://example.com/invalid poster.jpg",
                    "genreIds": [%d]
                }
                """.formatted(genreId);

        int moviesBefore =
                countRows("movies");

        mockMvc.perform(
                        post("/api/admin/movies")

                                .header(
                                        "Authorization",
                                        bearer(adminToken)
                                )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(json)
                )
                .andExpect(simpleError(
                        400,
                        "Bad Request",
                        "Invalid poster URL"
                ));

        assertEquals(
                moviesBefore,
                countRows("movies")
        );
    }

    @Test
    void shouldReturnMultipleSearchValidationErrors()
            throws Exception {

        mockMvc.perform(
                        get("/api/movies")

                                .param("year", "abc")

                                .param("size", "51")
                )
                .andExpect(apiError(
                        400,
                        "Bad Request",
                        "Validation failed"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors.year")
                                .value("Invalid value")
                )
                .andExpect(
                        jsonPath("$.fieldErrors.size")
                                .isNotEmpty()
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/movies")
                );
    }

    @Test
    void shouldReturnStandardErrorWithoutAuthentication()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me")
                )
                .andExpect(simpleError(
                        401,
                        "Unauthorized",
                        "Authentication required"
                ))
                .andExpect(
                        header().string(
                                "WWW-Authenticate",
                                "Bearer"
                        )
                );
    }

    @Test
    void shouldReturnStandardErrorForForbiddenAccess()
            throws Exception {

        mockMvc.perform(
                        get("/api/admin/users")

                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(simpleError(
                        403,
                        "Forbidden",
                        "Access denied"
                ));
    }

    @Test
    void shouldReturnStandardErrorForInvalidToken()
            throws Exception {

        mockMvc.perform(
                        get("/api/users/me")

                                .header(
                                        "Authorization",
                                        "Bearer invalid-token"
                                )
                )
                .andExpect(simpleError(
                        401,
                        "Unauthorized",
                        "Authentication required"
                ))
                .andExpect(
                        header().string(
                                "WWW-Authenticate",
                                "Bearer"
                        )
                );
    }

    @Test
    void shouldReturnStandardErrorForUnknownEndpoint()
            throws Exception {

        mockMvc.perform(
                        get("/api/non-existing-endpoint")

                                .header(
                                        "Authorization",
                                        bearer(userToken)
                                )
                )
                .andExpect(simpleError(
                        404,
                        "Not Found",
                        "Endpoint not found"
                ));
    }
}
