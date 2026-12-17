package bg.cinemacircle.controller;

import bg.cinemacircle.dto.response.WatchlistItemResponse;
import bg.cinemacircle.service.WatchlistService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import bg.cinemacircle.exception.GlobalExceptionHandler;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultMatcher;

public class WatchlistControllerTest {

    private MockMvc mockMvc;
    private WatchlistService service;

    private static final Long USER_ID = 3L;
    private static final Long ADMIN_ID = 4L;
    private static final Long MOVIE_ID = 1L;
    private static final Long WATCHLIST_ITEM_ID = 10L;

    private static final String WATCHLIST_URL =
            "/api/users/me/watchlist";

    private static final String WATCHLIST_MOVIE_URL =
            "/api/users/me/watchlist/{movieId}";

    @BeforeEach
    void setUp() {
        service = mock(WatchlistService.class);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new WatchlistController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(
                        new AuthenticationPrincipalArgumentResolver()
                )
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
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

    private WatchlistItemResponse watchlistResponse() {
        WatchlistItemResponse response =
                new WatchlistItemResponse();

        response.setId(WATCHLIST_ITEM_ID);
        response.setMovieId(MOVIE_ID);
        response.setMovieTitle("Arrival");
        response.setActive(true);
        response.setAddedAt(
                Instant.parse("2026-12-01T12:00:00Z")
        );

        return response;
    }

    private ResultMatcher invalidParameterError(String field) {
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
                    .value("Invalid request parameter")
                    .match(result);

            jsonPath("$.path")
                    .value(result.getRequest().getRequestURI())
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isMap().match(result);

            jsonPath("$.fieldErrors." + field)
                    .value("Invalid value").match(result);
        };
    }

    // Test 1: Get current user's watchlist

    @Test
    void getAllShouldReturnCurrentUserWatchlist()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyWatchlist(USER_ID, 0, 10))
                .thenReturn(List.of(watchlistResponse()));

        mockMvc.perform(get(WATCHLIST_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].movieId").value(1))
                .andExpect(
                        jsonPath("$[0].movieTitle").value("Arrival")
                )
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[0].addedAt").exists());

        verify(service).getMyWatchlist(USER_ID, 0, 10);
    }

    // Test 2: Empty watchlist

    @Test
    void getAllShouldReturnEmptyWatchlist()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyWatchlist(USER_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get(WATCHLIST_URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyWatchlist(USER_ID, 0, 10);
    }

    // Test 3: Custom pagination

    @Test
    void getAllShouldPassCustomPagination()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.getMyWatchlist(USER_ID, 2, 5))
                .thenReturn(List.of());

        mockMvc.perform(get(WATCHLIST_URL)
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyWatchlist(USER_ID, 2, 5);
    }

    // Test 4: Get ADMIN's own watchlist

    @Test
    void getAllShouldUseCurrentAdminId()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        when(service.getMyWatchlist(ADMIN_ID, 0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get(WATCHLIST_URL))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getMyWatchlist(ADMIN_ID, 0, 10);

        verify(service, never())
                .getMyWatchlist(USER_ID, 0, 10);
    }

    // Test 5: Add movie to watchlist

    @Test
    void addShouldReturnWatchlistItem()
            throws Exception {

        authenticate(USER_ID, "USER");

        when(service.add(USER_ID, MOVIE_ID))
                .thenReturn(watchlistResponse());

        mockMvc.perform(
                        put(WATCHLIST_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.movieId").value(1))
                .andExpect(
                        jsonPath("$.movieTitle").value("Arrival")
                )
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.addedAt").exists());

        verify(service).add(USER_ID, MOVIE_ID);
    }

    // Test 6: Repeated add returns the same service result

    @Test
    void addShouldReturnExistingWatchlistItemOnRepeatedRequest()
            throws Exception {

        authenticate(USER_ID, "USER");

        WatchlistItemResponse response =
                watchlistResponse();

        when(service.add(USER_ID, MOVIE_ID))
                .thenReturn(response);

        String firstResponse = mockMvc.perform(
                        put(WATCHLIST_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andReturn()
                .getResponse()
                .getContentAsString();

        mockMvc.perform(
                        put(WATCHLIST_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(content().json(firstResponse));

        verify(service, times(2))
                .add(USER_ID, MOVIE_ID);
    }

    // Test 7: ADMIN adds a movie to their own watchlist

    @Test
    void addShouldUseCurrentAdminId()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        when(service.add(ADMIN_ID, MOVIE_ID))
                .thenReturn(watchlistResponse());

        mockMvc.perform(
                        put(WATCHLIST_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movieId").value(1));

        verify(service).add(ADMIN_ID, MOVIE_ID);

        verify(service, never())
                .add(USER_ID, MOVIE_ID);
    }

    // Test 8: Remove movie from watchlist

    @Test
    void removeShouldReturnNoContent()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        delete(WATCHLIST_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).remove(USER_ID, MOVIE_ID);
    }

    // Test 9: ADMIN removes movie from their own watchlist

    @Test
    void removeShouldUseCurrentAdminId()
            throws Exception {

        authenticate(ADMIN_ID, "ADMIN");

        mockMvc.perform(
                        delete(WATCHLIST_MOVIE_URL, MOVIE_ID)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).remove(ADMIN_ID, MOVIE_ID);

        verify(service, never())
                .remove(USER_ID, MOVIE_ID);
    }

    // Test 10: Reject invalid movie ID when adding

    @Test
    void addShouldRejectInvalidMovieId()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        put(WATCHLIST_MOVIE_URL, "invalid-id")
                )
                .andExpect(invalidParameterError("movieId"));

        verifyNoInteractions(service);
    }

    // Test 11: Reject invalid movie ID when removing

    @Test
    void removeShouldRejectInvalidMovieId()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(
                        delete(WATCHLIST_MOVIE_URL, "invalid-id")
                )
                .andExpect(invalidParameterError("movieId"));

        verifyNoInteractions(service);
    }

    // Test 12: Reject non-numeric page parameter

    @Test
    void getAllShouldRejectInvalidPage()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(get(WATCHLIST_URL)
                        .param("page", "invalid"))
                .andExpect(invalidParameterError("page"));

        verifyNoInteractions(service);
    }

    // Test 13: Reject non-numeric size parameter

    @Test
    void getAllShouldRejectInvalidSize()
            throws Exception {

        authenticate(USER_ID, "USER");

        mockMvc.perform(get(WATCHLIST_URL)
                        .param("size", "invalid"))
                .andExpect(invalidParameterError("size"));

        verifyNoInteractions(service);
    }

    // Test 14: Return inactive movie in personal watchlist

    @Test
    void getAllShouldReturnInactiveMovie()
            throws Exception {

        authenticate(USER_ID, "USER");

        WatchlistItemResponse response =
                watchlistResponse();

        response.setActive(false);

        when(service.getMyWatchlist(USER_ID, 0, 10))
                .thenReturn(List.of(response));

        mockMvc.perform(get(WATCHLIST_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].movieId").value(1))
                .andExpect(jsonPath("$[0].active").value(false));

        verify(service).getMyWatchlist(USER_ID, 0, 10);
    }
}
