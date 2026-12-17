package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.dto.response.WatchedMovieResponse;
import bg.cinemacircle.service.WatchedService;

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
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import bg.cinemacircle.exception.GlobalExceptionHandler;
import org.springframework.test.web.servlet.ResultMatcher;

public class WatchedControllerTest {

    private MockMvc mockMvc;
    private WatchedService service;
    private LocalValidatorFactoryBean validator;

    private static final Long USER_ID = 3L;
    private static final Long ADMIN_ID = 4L;
    private static final Long MOVIE_ID = 1L;
    private static final Long WATCHED_ID = 10L;

    private static final String WATCHED_URL =
            "/api/users/me/watched";

    private static final String WATCHED_MOVIE_URL =
            "/api/users/me/watched/{movieId}";

    private static final Instant WATCHED_AT =
            Instant.parse("2026-12-01T12:00:00Z");

    @BeforeEach
    void setUp() {
        service = mock(WatchedService.class);

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new WatchedController(service))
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

    private WatchedMovieResponse watchedResponse() {
        WatchedMovieResponse response =
                new WatchedMovieResponse();

        response.setId(WATCHED_ID);
        response.setMovieId(MOVIE_ID);
        response.setMovieTitle("Arrival");
        response.setActive(true);
        response.setWatchedAt(WATCHED_AT);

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

    // Test 1: Get current user's watched history

    @Test
    void getAllShouldReturnCurrentUserHistory()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyHistory(USER_ID, 0, 10))
                .thenReturn(List.of(watchedResponse()));

        mockMvc.perform(get(WATCHED_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].movieId").value(1))
                .andExpect(
                        jsonPath("$[0].movieTitle").value("Arrival")
                )
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].watchedAt").exists());

        verify(service).getMyHistory(USER_ID, 0, 10);
    }

    // Test 2: Empty watched history

    @Test
    void getAllShouldReturnEmptyHistory()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyHistory(USER_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get(WATCHED_URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyHistory(USER_ID, 0, 10);
    }

    // Test 3: Custom pagination

    @Test
    void getAllShouldPassCustomPagination()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyHistory(USER_ID, 2, 5))
                .thenReturn(List.of());

        mockMvc.perform(get(WATCHED_URL)
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyHistory(USER_ID, 2, 5);
    }

    // Test 4: Get ADMIN's own watched history

    @Test
    void getAllShouldUseCurrentAdminId()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        when(service.getMyHistory(ADMIN_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get(WATCHED_URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyHistory(ADMIN_ID, 0, 10);

        verify(service, never())
                .getMyHistory(USER_ID, 0, 10);
    }

    // Test 5: Mark movie as watched without date

    @Test
    void markAsWatchedShouldAcceptEmptyObject()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        )).thenReturn(watchedResponse());

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.movieId").value(1))
                .andExpect(
                        jsonPath("$.movieTitle").value("Arrival")
                )
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.watchedAt").exists());

        ArgumentCaptor<WatchedRequest> captor =
                ArgumentCaptor.forClass(WatchedRequest.class);

        verify(service).markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertNull(captor.getValue().getWatchedAt());
    }

    // Test 6: Mark movie as watched with explicit date

    @Test
    void markAsWatchedShouldAcceptPastDate()
            throws Exception {

        authenticate(USER_ID, "USER");

        Instant pastDate =
                Instant.now()
                        .minus(1, ChronoUnit.DAYS)
                        .truncatedTo(ChronoUnit.SECONDS);

        WatchedMovieResponse response =
                watchedResponse();

        response.setWatchedAt(pastDate);

        when(service.markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        )).thenReturn(response);

        String json = """
                {
                    "watchedAt": "%s"
                }
                """.formatted(pastDate);

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movieId").value(1))
                .andExpect(jsonPath("$.watchedAt").exists());

        ArgumentCaptor<WatchedRequest> captor =
                ArgumentCaptor.forClass(WatchedRequest.class);

        verify(service).markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                pastDate,
                captor.getValue().getWatchedAt()
        );
    }

    // Test 7: Accept null watchedAt

    @Test
    void markAsWatchedShouldAcceptNullDate()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        )).thenReturn(watchedResponse());

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "watchedAt": null
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.watchedAt").exists());

        ArgumentCaptor<WatchedRequest> captor =
                ArgumentCaptor.forClass(WatchedRequest.class);

        verify(service).markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertNull(captor.getValue().getWatchedAt());
    }

    // Test 8: Reject future watchedAt

    @Test
    void markAsWatchedShouldRejectFutureDate()
            throws Exception {

        authenticate(USER_ID, "USER");

        Instant futureDate =
                Instant.now().plus(1, ChronoUnit.DAYS);

        String json = """
                {
                    "watchedAt": "%s"
                }
                """.formatted(futureDate);

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(validationError("watchedAt"));

        verifyNoInteractions(service);
    }

    // Test 9: Reject invalid date format

    @Test
    void markAsWatchedShouldRejectInvalidDateFormat()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "watchedAt": "invalid-date"
                                        }
                                        """)
                )
                .andExpect(
                        badRequestError("Missing or invalid JSON body")
                )
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verifyNoInteractions(service);
    }

    // Test 10: Reject missing request body

    @Test
    void markAsWatchedShouldRejectMissingBody()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                )
                .andExpect(
                        badRequestError("Missing or invalid JSON body")
                )
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verifyNoInteractions(service);
    }

    // Test 11: Repeated mark returns same service result

    @Test
    void markAsWatchedShouldReturnSameResultOnRepeatedRequest()
            throws Exception {

        authenticate(USER_ID, "USER");

        WatchedMovieResponse response =
                watchedResponse();

        when(service.markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        )).thenReturn(response);

        String firstResponse = mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andReturn()
                .getResponse()
                .getContentAsString();

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(content().json(firstResponse));

        verify(service, times(2)).markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        );
    }

    // Test 12: ADMIN marks movie as watched

    @Test
    void markAsWatchedShouldUseCurrentAdminId()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        when(service.markAsWatched(
                eq(ADMIN_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        )).thenReturn(watchedResponse());

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movieId").value(1));

        verify(service).markAsWatched(
                eq(ADMIN_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        );

        verify(service, never()).markAsWatched(
                eq(USER_ID),
                eq(MOVIE_ID),
                any(WatchedRequest.class)
        );
    }

    // Test 13: Remove movie from history

    @Test
    void removeShouldReturnNoContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        delete(WATCHED_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).remove(USER_ID, MOVIE_ID);
    }

    // Test 14: ADMIN removes movie from own history

    @Test
    void removeShouldUseCurrentAdminId()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        mockMvc.perform(
                        delete(WATCHED_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).remove(ADMIN_ID, MOVIE_ID);

        verify(service, never())
                .remove(USER_ID, MOVIE_ID);
    }

    // Test 15: Reject invalid movie ID when marking

    @Test
    void markAsWatchedShouldRejectInvalidMovieId()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        put(WATCHED_MOVIE_URL, "invalid-id")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(invalidParameterError("movieId"));

        verifyNoInteractions(service);
    }

    // Test 16: Reject invalid movie ID when removing

    @Test
    void removeShouldRejectInvalidMovieId()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        delete(WATCHED_MOVIE_URL, "invalid-id")
                )
                .andExpect(invalidParameterError("movieId"));

        verifyNoInteractions(service);
    }

    // Test 17: Reject invalid page parameter

    @Test
    void getAllShouldRejectInvalidPage()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(get(WATCHED_URL)
                        .param("page", "invalid"))
                .andExpect(invalidParameterError("page"));

        verifyNoInteractions(service);
    }

    // Test 18: Reject invalid size parameter

    @Test
    void getAllShouldRejectInvalidSize()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(get(WATCHED_URL)
                        .param("size", "invalid"))
                .andExpect(invalidParameterError("size"));

        verifyNoInteractions(service);
    }

    // Test 19: Return inactive movie in watched history

    @Test
    void getAllShouldReturnInactiveMovie()
            throws Exception {

        authenticate(USER_ID, "USER");

        WatchedMovieResponse response =
                watchedResponse();

        response.setActive(false);

        when(service.getMyHistory(USER_ID, 0, 10))
                .thenReturn(List.of(response));

        mockMvc.perform(get(WATCHED_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].movieId").value(1))
                .andExpect(jsonPath("$[0].active").value(false));

        verify(service).getMyHistory(USER_ID, 0, 10);
    }
}