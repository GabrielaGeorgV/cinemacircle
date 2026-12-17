package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.RatingRequest;
import bg.cinemacircle.dto.response.RatingResponse;
import bg.cinemacircle.service.RatingService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;

import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import bg.cinemacircle.exception.GlobalExceptionHandler;
import org.springframework.test.web.servlet.ResultMatcher;

public class RatingControllerTest {

    private MockMvc mockMvc;
    private RatingService service;
    private LocalValidatorFactoryBean validator;

    private static final Long USER_ID = 3L;
    private static final Long ADMIN_ID = 4L;
    private static final Long MOVIE_ID = 1L;
    private static final Long RATING_ID = 10L;

    private static final String RATINGS_URL =
            "/api/movies/{movieId}/ratings";

    private static final String MY_RATING_URL =
            "/api/movies/{movieId}/ratings/me";

    @BeforeEach
    void setUp() {
        service = mock(RatingService.class);

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new RatingController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setCustomArgumentResolvers(
                        new AuthenticationPrincipalArgumentResolver()
                )
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        validator.close();
    }

    private void authenticate(Long userId, String role) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(userId.toString())
                .build();

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(
                        jwt,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_" + role
                                )
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    private RatingResponse ratingResponse(
            Long id,
            Long userId,
            int score
    ) {
        RatingResponse response = new RatingResponse();

        response.setId(id);
        response.setMovieId(MOVIE_ID);
        response.setUserId(userId);
        response.setScore(score);

        return response;
    }

    private ResultMatcher badRequestError(String message) {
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
                    .value(message).match(result);

            jsonPath("$.path")
                    .value(result.getRequest().getRequestURI())
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isMap().match(result);
        };
    }

    private ResultMatcher validationError(String field) {
        return result -> {
            badRequestError("Validation failed")
                    .match(result);

            jsonPath("$.fieldErrors." + field)
                    .isNotEmpty().match(result);
        };
    }

    private ResultMatcher invalidParameterError(String field) {
        return result -> {
            badRequestError("Invalid request parameter")
                    .match(result);

            jsonPath("$.fieldErrors." + field)
                    .value("Invalid value").match(result);
        };
    }

    // Test 1: Public movie ratings

    @Test
    void getMovieRatingsShouldReturnRatings() throws Exception {
        when(service.getMovieRatings(MOVIE_ID, 0, 10))
                .thenReturn(List.of(
                        ratingResponse(10L, USER_ID, 8),
                        ratingResponse(11L, ADMIN_ID, 6)
                ));

        mockMvc.perform(get(RATINGS_URL, MOVIE_ID)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].movieId").value(1))
                .andExpect(jsonPath("$[0].userId").value(3))
                .andExpect(jsonPath("$[0].score").value(8))
                .andExpect(jsonPath("$[1].userId").value(4))
                .andExpect(jsonPath("$[1].score").value(6));

        verify(service).getMovieRatings(MOVIE_ID, 0, 10);
    }

    // Test 2: Empty rating list and default pagination

    @Test
    void getMovieRatingsShouldReturnEmptyList() throws Exception {
        when(service.getMovieRatings(MOVIE_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get(RATINGS_URL, MOVIE_ID))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMovieRatings(MOVIE_ID, 0, 10);
    }

    // Test 3: Custom pagination

    @Test
    void getMovieRatingsShouldPassPagination() throws Exception {
        when(service.getMovieRatings(MOVIE_ID, 2, 5))
                .thenReturn(List.of());

        mockMvc.perform(get(RATINGS_URL, MOVIE_ID)
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMovieRatings(MOVIE_ID, 2, 5);
    }

    // Test 4: Get current USER rating

    @Test
    void getMyRatingShouldReturnCurrentUserRating()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyRating(USER_ID, MOVIE_ID))
                .thenReturn(
                        ratingResponse(RATING_ID, USER_ID, 8)
                );

        mockMvc.perform(get(MY_RATING_URL, MOVIE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.movieId").value(1))
                .andExpect(jsonPath("$.userId").value(3))
                .andExpect(jsonPath("$.score").value(8));

        verify(service).getMyRating(USER_ID, MOVIE_ID);
    }

    // Test 5: Get current ADMIN rating

    @Test
    void getMyRatingShouldReturnCurrentAdminRating()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        when(service.getMyRating(ADMIN_ID, MOVIE_ID))
                .thenReturn(
                        ratingResponse(11L, ADMIN_ID, 6)
                );

        mockMvc.perform(get(MY_RATING_URL, MOVIE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(4))
                .andExpect(jsonPath("$.score").value(6));

        verify(service).getMyRating(ADMIN_ID, MOVIE_ID);
    }

    // Test 6: Set rating

    @Test
    void setRatingShouldReturnSavedRating() throws Exception {
        authenticate(USER_ID, "USER");

        when(service.setRating(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(RatingRequest.class)
        )).thenReturn(
                ratingResponse(RATING_ID, USER_ID, 8)
        );

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "score": 8
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.movieId").value(1))
                .andExpect(jsonPath("$.userId").value(3))
                .andExpect(jsonPath("$.score").value(8));

        ArgumentCaptor<RatingRequest> captor =
                ArgumentCaptor.forClass(RatingRequest.class);

        verify(service).setRating(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                Integer.valueOf(8),
                captor.getValue().getScore()
        );
    }

    // Test 7: Update rating to maximum value

    @Test
    void setRatingShouldAcceptMaximumScore() throws Exception {
        authenticate(USER_ID, "USER");

        when(service.setRating(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(RatingRequest.class)
        )).thenReturn(
                ratingResponse(RATING_ID, USER_ID, 10)
        );

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "score": 10
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.score").value(10));

        ArgumentCaptor<RatingRequest> captor =
                ArgumentCaptor.forClass(RatingRequest.class);

        verify(service).setRating(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                Integer.valueOf(10),
                captor.getValue().getScore()
        );
    }

    // Test 8: Accept minimum score

    @Test
    void setRatingShouldAcceptMinimumScore() throws Exception {
        authenticate(USER_ID, "USER");

        when(service.setRating(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(RatingRequest.class)
        )).thenReturn(
                ratingResponse(RATING_ID, USER_ID, 1)
        );

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "score": 1
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(1));

        ArgumentCaptor<RatingRequest> captor =
                ArgumentCaptor.forClass(RatingRequest.class);

        verify(service).setRating(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                Integer.valueOf(1),
                captor.getValue().getScore()
        );
    }

    // Test 9: Delete current user's rating

    @Test
    void deleteMyRatingShouldReturnNoContent() throws Exception {
        authenticate(USER_ID, "USER");

        mockMvc.perform(delete(MY_RATING_URL, MOVIE_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).deleteMyRating(USER_ID, MOVIE_ID);
    }

    // Test 10: Reject score below minimum

    @Test
    void setRatingShouldRejectScoreBelowMinimum()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "score": 0
                                }
                                """))
                .andExpect(validationError("score"));

        verifyNoInteractions(service);
    }

    // Test 11: Reject score above maximum

    @Test
    void setRatingShouldRejectScoreAboveMaximum()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "score": 11
                                }
                                """))
                .andExpect(validationError("score"));

        verifyNoInteractions(service);
    }

    // Test 12: Reject missing score

    @Test
    void setRatingShouldRejectMissingScore() throws Exception {
        authenticate(USER_ID, "USER");

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(validationError("score"));

        verifyNoInteractions(service);
    }

    // Test 13: Reject null score

    @Test
    void setRatingShouldRejectNullScore() throws Exception {
        authenticate(USER_ID, "USER");

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "score": null
                                }
                                """))
                .andExpect(validationError("score"));

        verifyNoInteractions(service);
    }

    // Test 14: Reject missing request body

    @Test
    void setRatingShouldRejectMissingBody() throws Exception {
        authenticate(USER_ID, "USER");

        mockMvc.perform(put(MY_RATING_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(
                        badRequestError("Missing or invalid JSON body")
                )
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verifyNoInteractions(service);
    }

    // Test 15: Reject non-numeric movie ID

    @Test
    void getMovieRatingsShouldRejectInvalidMovieId()
            throws Exception {

        mockMvc.perform(get(RATINGS_URL, "invalid-id"))
                .andExpect(invalidParameterError("movieId"));

        verifyNoInteractions(service);
    }

    // Test 16: Reject non-numeric pagination

    @Test
    void getMovieRatingsShouldRejectInvalidPagination()
            throws Exception {

        mockMvc.perform(get(RATINGS_URL, MOVIE_ID)
                        .param("page", "invalid"))
                .andExpect(invalidParameterError("page"));

        verifyNoInteractions(service);
    }
}

