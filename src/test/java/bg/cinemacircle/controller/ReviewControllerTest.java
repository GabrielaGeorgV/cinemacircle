package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.ReviewRequest;
import bg.cinemacircle.dto.response.ReviewResponse;
import bg.cinemacircle.service.ReviewService;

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

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import bg.cinemacircle.exception.GlobalExceptionHandler;
import org.springframework.test.web.servlet.ResultMatcher;

public class ReviewControllerTest {

    private MockMvc mockMvc;
    private ReviewService service;
    private LocalValidatorFactoryBean validator;

    private static final Long USER_ID = 3L;
    private static final Long ADMIN_ID = 4L;
    private static final Long MOVIE_ID = 1L;
    private static final Long REVIEW_ID = 1L;

    private static final String MOVIE_REVIEWS_URL =
            "/api/movies/{movieId}/reviews";

    private static final String MY_REVIEWS_URL =
            "/api/users/me/reviews";

    private static final String REVIEW_URL =
            "/api/reviews/{reviewId}";

    private static final String REVIEW_CONTENT =
            "A thoughtful film with an excellent ending.";

    private static final String UPDATED_CONTENT =
            "An excellent science fiction film with a compelling story.";

    @BeforeEach
    void setUp() {
        service = mock(ReviewService.class);

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new ReviewController(service))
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

    private ReviewResponse reviewResponse(String content) {
        ReviewResponse response = new ReviewResponse();

        response.setId(REVIEW_ID);
        response.setMovieId(MOVIE_ID);
        response.setMovieTitle("Arrival");
        response.setAuthorId(USER_ID);
        response.setAuthorUsername("restuser");
        response.setContent(content);
        response.setCreatedAt(
                Instant.parse("2026-12-01T12:00:00Z")
        );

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

    // Test 1: Public movie reviews

    @Test
    void getMovieReviewsShouldReturnReviews() throws Exception {
        when(service.getMovieReviews(MOVIE_ID, 0, 10))
                .thenReturn(List.of(
                        reviewResponse(REVIEW_CONTENT)
                ));

        mockMvc.perform(get(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].movieId").value(1))
                .andExpect(
                        jsonPath("$[0].movieTitle").value("Arrival")
                )
                .andExpect(jsonPath("$[0].authorId").value(3))
                .andExpect(
                        jsonPath("$[0].authorUsername")
                                .value("restuser")
                )
                .andExpect(
                        jsonPath("$[0].content")
                                .value(REVIEW_CONTENT)
                )
                .andExpect(jsonPath("$[0].createdAt").exists())
                .andExpect(jsonPath("$[0].email").doesNotExist())
                .andExpect(jsonPath("$[0].role").doesNotExist())
                .andExpect(jsonPath("$[0].enabled").doesNotExist())
                .andExpect(
                        jsonPath("$[0].passwordHash").doesNotExist()
                );

        verify(service).getMovieReviews(MOVIE_ID, 0, 10);
    }

    // Test 2: Empty movie review list

    @Test
    void getMovieReviewsShouldReturnEmptyList()
            throws Exception {

        when(service.getMovieReviews(MOVIE_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get(MOVIE_REVIEWS_URL, MOVIE_ID))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMovieReviews(MOVIE_ID, 0, 10);
    }

    // Test 3: Custom movie review pagination

    @Test
    void getMovieReviewsShouldPassPagination()
            throws Exception {

        when(service.getMovieReviews(MOVIE_ID, 2, 5))
                .thenReturn(List.of());

        mockMvc.perform(get(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMovieReviews(MOVIE_ID, 2, 5);
    }

    // Test 4: Get current user's reviews

    @Test
    void getMyReviewsShouldReturnCurrentUserReviews()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyReviews(USER_ID, 0, 10))
                .thenReturn(List.of(
                        reviewResponse(REVIEW_CONTENT)
                ));

        mockMvc.perform(get(MY_REVIEWS_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].authorId").value(3))
                .andExpect(
                        jsonPath("$[0].content")
                                .value(REVIEW_CONTENT)
                );

        verify(service).getMyReviews(USER_ID, 0, 10);
    }

    // Test 5: Empty personal review list

    @Test
    void getMyReviewsShouldReturnEmptyList()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyReviews(USER_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get(MY_REVIEWS_URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyReviews(USER_ID, 0, 10);
    }

    // Test 6: Personal review pagination

    @Test
    void getMyReviewsShouldPassPagination()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyReviews(USER_ID, 1, 5))
                .thenReturn(List.of());

        mockMvc.perform(get(MY_REVIEWS_URL)
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyReviews(USER_ID, 1, 5);
    }

    // Test 7: Create review

    @Test
    void createShouldReturnCreatedReview()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.create(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(ReviewRequest.class)
        )).thenReturn(reviewResponse(REVIEW_CONTENT));

        String json = """
                {
                    "content": "%s"
                }
                """.formatted(REVIEW_CONTENT);

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.movieId").value(1))
                .andExpect(jsonPath("$.authorId").value(3))
                .andExpect(
                        jsonPath("$.content")
                                .value(REVIEW_CONTENT)
                );

        ArgumentCaptor<ReviewRequest> captor =
                ArgumentCaptor.forClass(ReviewRequest.class);

        verify(service).create(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                REVIEW_CONTENT,
                captor.getValue().getContent()
        );
    }

    // Test 8: Update own review

    @Test
    void updateShouldReturnUpdatedReview()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.update(
                eq(USER_ID),
                eq(REVIEW_ID),
                any(ReviewRequest.class)
        )).thenReturn(reviewResponse(UPDATED_CONTENT));

        String json = """
                {
                    "content": "%s"
                }
                """.formatted(UPDATED_CONTENT);

        mockMvc.perform(put(REVIEW_URL, REVIEW_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.authorId").value(3))
                .andExpect(
                        jsonPath("$.content")
                                .value(UPDATED_CONTENT)
                );

        ArgumentCaptor<ReviewRequest> captor =
                ArgumentCaptor.forClass(ReviewRequest.class);

        verify(service).update(
                eq(USER_ID),
                eq(REVIEW_ID),
                captor.capture()
        );

        assertEquals(
                UPDATED_CONTENT,
                captor.getValue().getContent()
        );
    }

    // Test 9: Delete review as author

    @Test
    void deleteShouldReturnNoContentForAuthor()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(delete(REVIEW_URL, REVIEW_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).delete(USER_ID, REVIEW_ID);
    }

    // Test 10: Delete review as ADMIN

    @Test
    void deleteShouldReturnNoContentForAdmin()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        mockMvc.perform(delete(REVIEW_URL, REVIEW_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).delete(ADMIN_ID, REVIEW_ID);
    }

    // Test 11: Reject empty review

    @Test
    void createShouldRejectEmptyContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "content": ""
                                }
                                """))
                .andExpect(validationError("content"));

        verifyNoInteractions(service);
    }

    // Test 12: Reject whitespace-only review

    @Test
    void createShouldRejectBlankContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        String json = """
                {
                    "content": "%s"
                }
                """.formatted(" ".repeat(20));

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(validationError("content"));

        verifyNoInteractions(service);
    }

    // Test 13: Reject review shorter than 10 characters

    @Test
    void createShouldRejectShortContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "content": "123456789"
                                }
                                """))
                .andExpect(validationError("content"));

        verifyNoInteractions(service);
    }

    // Test 14: Accept minimum content length

    @Test
    void createShouldAcceptMinimumContentLength()
            throws Exception {

        authenticate(USER_ID, "USER");

        String minimumContent = "1234567890";

        when(service.create(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(ReviewRequest.class)
        )).thenReturn(reviewResponse(minimumContent));

        String json = """
                {
                    "content": "%s"
                }
                """.formatted(minimumContent);

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.content")
                                .value(minimumContent)
                );

        ArgumentCaptor<ReviewRequest> captor =
                ArgumentCaptor.forClass(ReviewRequest.class);

        verify(service).create(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                minimumContent,
                captor.getValue().getContent()
        );
    }

    // Test 15: Accept maximum content length

    @Test
    void createShouldAcceptMaximumContentLength()
            throws Exception {

        authenticate(USER_ID, "USER");

        String maximumContent = "a".repeat(5000);

        when(service.create(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(ReviewRequest.class)
        )).thenReturn(reviewResponse(maximumContent));

        String json = """
                {
                    "content": "%s"
                }
                """.formatted(maximumContent);

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.content")
                                .value(maximumContent)
                );

        ArgumentCaptor<ReviewRequest> captor =
                ArgumentCaptor.forClass(ReviewRequest.class);

        verify(service).create(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                maximumContent,
                captor.getValue().getContent()
        );
    }

    // Test 16: Reject content longer than 5000 characters

    @Test
    void createShouldRejectTooLongContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        String longContent = "a".repeat(5001);

        String json = """
                {
                    "content": "%s"
                }
                """.formatted(longContent);

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(validationError("content"));

        verifyNoInteractions(service);
    }

    // Test 17: Reject missing content field

    @Test
    void createShouldRejectMissingContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(validationError("content"));

        verifyNoInteractions(service);
    }

    // Test 18: Reject null content

    @Test
    void createShouldRejectNullContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "content": null
                                }
                                """))
                .andExpect(validationError("content"));

        verifyNoInteractions(service);
    }

    // Test 19: Reject invalid review update

    @Test
    void updateShouldRejectInvalidContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(put(REVIEW_URL, REVIEW_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "content": "Short"
                                }
                                """))
                .andExpect(validationError("content"));

        verifyNoInteractions(service);
    }

    // Test 20: Reject non-numeric movie ID

    @Test
    void getMovieReviewsShouldRejectInvalidMovieId()
            throws Exception {

        mockMvc.perform(
                        get(MOVIE_REVIEWS_URL, "invalid-id")
                )
                .andExpect(invalidParameterError("movieId"));

        verifyNoInteractions(service);
    }

    // Test 21: Reject non-numeric review ID

    @Test
    void deleteShouldRejectInvalidReviewId()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        delete(REVIEW_URL, "invalid-id")
                )
                .andExpect(invalidParameterError("reviewId"));

        verifyNoInteractions(service);
    }

    // Test 22: Reject missing request body

    @Test
    void createShouldRejectMissingBody()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(post(MOVIE_REVIEWS_URL, MOVIE_ID)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(
                        badRequestError("Missing or invalid JSON body")
                )
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verifyNoInteractions(service);
    }
}