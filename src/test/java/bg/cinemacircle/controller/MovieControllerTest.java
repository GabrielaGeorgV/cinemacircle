package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.request.MovieSearchRequest;
import bg.cinemacircle.dto.response.MovieResponse;
import bg.cinemacircle.exception.GlobalExceptionHandler;
import bg.cinemacircle.service.MovieService;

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
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class MovieControllerTest {

    private MovieService movieService;

    private MockMvc mockMvc;

    private LocalValidatorFactoryBean validator;

    private static final Long ADMIN_ID = 10L;

    private static final Long MOVIE_ID = 1L;

    @BeforeEach
    void setUp() {

        SecurityContextHolder.clearContext();

        movieService = mock(MovieService.class);

        validator = new LocalValidatorFactoryBean();

        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new MovieController(movieService)
                )
                .setControllerAdvice(
                        new GlobalExceptionHandler()
                )
                .setCustomArgumentResolvers(
                        new AuthenticationPrincipalArgumentResolver()
                )
                .setValidator(validator)
                .build();
    }

    @AfterEach
    void tearDown() {

        SecurityContextHolder.clearContext();

        validator.close();
    }

    private void authenticateAdmin(Long userId) {

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(userId.toString())
                .build();

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(
                        jwt,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_ADMIN"
                                )
                        )
                );

        SecurityContextHolder
                .getContext()
                .setAuthentication(authentication);
    }

    private MovieResponse createMovieResponse(
            Long id,
            String title
    ) {

        MovieResponse response = new MovieResponse();

        response.setId(id);

        response.setTitle(title);

        response.setDescription(
                "A science fiction drama."
        );

        response.setReleaseYear(2016);

        response.setDurationMinutes(116);

        response.setPosterUrl(
                "https://example.com/poster.jpg"
        );

        response.setActive(true);

        return response;
    }

    private String validMovieJson() {

        return """
                {
                    "title": "Arrival",
                    "description": "A science fiction drama.",
                    "releaseYear": 2016,
                    "durationMinutes": 116,
                    "posterUrl": "https://example.com/poster.jpg",
                    "genreIds": [1, 2]
                }
                """;
    }

    private ResultMatcher validationError(String field) {

        return result -> {

            status()
                    .isBadRequest()
                    .match(result);

            content()
                    .contentTypeCompatibleWith(
                            MediaType.APPLICATION_JSON
                    )
                    .match(result);

            jsonPath("$.status")
                    .value(400)
                    .match(result);

            jsonPath("$.error")
                    .value("Bad Request")
                    .match(result);

            jsonPath("$.message")
                    .value("Validation failed")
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

            jsonPath("$.fieldErrors." + field)
                    .isNotEmpty()
                    .match(result);
        };
    }

    // Test 1: Get all movies

    @Test
    void shouldReturnMovieCatalog() throws Exception {

        MovieResponse movie = createMovieResponse(
                MOVIE_ID,
                "Arrival"
        );

        when(movieService.search(
                any(MovieSearchRequest.class)
        )).thenReturn(List.of(movie));

        mockMvc.perform(get("/api/movies"))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$").isArray())

                .andExpect(jsonPath("$.length()").value(1))

                .andExpect(jsonPath("$[0].id").value(1))

                .andExpect(
                        jsonPath("$[0].title")
                                .value("Arrival")
                )

                .andExpect(
                        jsonPath("$[0].releaseYear")
                                .value(2016)
                )

                .andExpect(
                        jsonPath("$[0].durationMinutes")
                                .value(116)
                )

                .andExpect(
                        jsonPath("$[0].active")
                                .value(true)
                );

        verify(movieService).search(
                any(MovieSearchRequest.class)
        );
    }

    // Test 2: Search movies using filters

    @Test
    void shouldSearchMoviesUsingFilters()
            throws Exception {

        MovieResponse movie = createMovieResponse(
                MOVIE_ID,
                "Arrival"
        );

        when(movieService.search(
                any(MovieSearchRequest.class)
        )).thenReturn(List.of(movie));

        mockMvc.perform(
                        get("/api/movies")

                                .param("title", "Arrival")

                                .param("year", "2016")

                                .param("genreId", "2")

                                .param("minScore", "8")

                                .param("page", "1")

                                .param("size", "5")
                )

                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.length()")
                                .value(1)
                )

                .andExpect(
                        jsonPath("$[0].title")
                                .value("Arrival")
                );

        ArgumentCaptor<MovieSearchRequest> captor =
                ArgumentCaptor.forClass(
                        MovieSearchRequest.class
                );

        verify(movieService).search(
                captor.capture()
        );

        MovieSearchRequest request =
                captor.getValue();

        assertEquals(
                "Arrival",
                request.getTitle()
        );

        assertEquals(
                2016,
                request.getYear()
        );

        assertEquals(
                2L,
                request.getGenreId()
        );

        assertEquals(
                8,
                request.getMinScore()
        );

        assertEquals(
                1,
                request.getPage()
        );

        assertEquals(
                5,
                request.getSize()
        );
    }

    // Test 3: Empty movie catalog

    @Test
    void shouldReturnEmptyMovieCatalog()
            throws Exception {

        when(movieService.search(
                any(MovieSearchRequest.class)
        )).thenReturn(List.of());

        mockMvc.perform(get("/api/movies"))

                .andExpect(status().isOk())

                .andExpect(
                        content().json("[]")
                );

        verify(movieService).search(
                any(MovieSearchRequest.class)
        );
    }

    // Test 4: Get top-rated movies

    @Test
    void shouldReturnTopRatedMovies()
            throws Exception {

        MovieResponse movie = createMovieResponse(
                MOVIE_ID,
                "Arrival"
        );

        when(movieService.getTopRated(0, 5))
                .thenReturn(List.of(movie));

        mockMvc.perform(
                        get("/api/movies/top-rated")

                                .param("page", "0")

                                .param("size", "5")
                )

                .andExpect(status().isOk())

                .andExpect(jsonPath("$").isArray())

                .andExpect(
                        jsonPath("$.length()")
                                .value(1)
                )

                .andExpect(
                        jsonPath("$[0].title")
                                .value("Arrival")
                );

        verify(movieService)
                .getTopRated(0, 5);
    }

    // Test 5: Default pagination

    @Test
    void shouldUseDefaultTopRatedPagination()
            throws Exception {

        when(movieService.getTopRated(0, 10))
                .thenReturn(List.of());

        mockMvc.perform(
                        get("/api/movies/top-rated")
                )

                .andExpect(status().isOk())

                .andExpect(
                        content().json("[]")
                );

        verify(movieService)
                .getTopRated(0, 10);
    }

    // Test 6: Get movie by ID

    @Test
    void shouldReturnMovieById()
            throws Exception {

        MovieResponse movie = createMovieResponse(
                MOVIE_ID,
                "Arrival"
        );

        when(movieService.getById(MOVIE_ID))
                .thenReturn(movie);

        mockMvc.perform(
                        get(
                                "/api/movies/{movieId}",
                                MOVIE_ID
                        )
                )

                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.id").value(1)
                )

                .andExpect(
                        jsonPath("$.title")
                                .value("Arrival")
                )

                .andExpect(
                        jsonPath("$.description")
                                .value(
                                        "A science fiction drama."
                                )
                )

                .andExpect(
                        jsonPath("$.releaseYear")
                                .value(2016)
                )

                .andExpect(
                        jsonPath("$.durationMinutes")
                                .value(116)
                )

                .andExpect(
                        jsonPath("$.active")
                                .value(true)
                );

        verify(movieService)
                .getById(MOVIE_ID);
    }

    // Test 7: ADMIN creates a movie

    @Test
    void shouldCreateMovie()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        MovieResponse movie = createMovieResponse(
                MOVIE_ID,
                "Arrival"
        );

        when(movieService.create(
                eq(ADMIN_ID),
                any(MovieRequest.class)
        )).thenReturn(movie);

        mockMvc.perform(
                        post("/api/admin/movies")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(validMovieJson())
                )

                .andExpect(status().isCreated())

                .andExpect(
                        jsonPath("$.id").value(1)
                )

                .andExpect(
                        jsonPath("$.title")
                                .value("Arrival")
                )

                .andExpect(
                        jsonPath("$.releaseYear")
                                .value(2016)
                )

                .andExpect(
                        jsonPath("$.durationMinutes")
                                .value(116)
                )

                .andExpect(
                        jsonPath("$.active")
                                .value(true)
                );

        ArgumentCaptor<MovieRequest> captor =
                ArgumentCaptor.forClass(
                        MovieRequest.class
                );

        verify(movieService).create(
                eq(ADMIN_ID),
                captor.capture()
        );

        MovieRequest request = captor.getValue();

        assertEquals(
                "Arrival",
                request.getTitle()
        );

        assertEquals(
                "A science fiction drama.",
                request.getDescription()
        );

        assertEquals(
                2016,
                request.getReleaseYear()
        );

        assertEquals(
                116,
                request.getDurationMinutes()
        );

        assertEquals(
                "https://example.com/poster.jpg",
                request.getPosterUrl()
        );

        assertEquals(
                Set.of(1L, 2L),
                request.getGenreIds()
        );
    }

    // Test 8: ADMIN updates a movie

    @Test
    void shouldUpdateMovie()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        MovieResponse movie = createMovieResponse(
                MOVIE_ID,
                "Arrival Updated"
        );

        when(movieService.update(
                eq(ADMIN_ID),
                eq(MOVIE_ID),
                any(MovieRequest.class)
        )).thenReturn(movie);

        String requestJson = """
                {
                    "title": "Arrival Updated",
                    "description": "Updated movie description.",
                    "releaseYear": 2016,
                    "durationMinutes": 120,
                    "posterUrl": "https://example.com/poster.jpg",
                    "genreIds": [1, 2]
                }
                """;

        movie.setDescription(
                "Updated movie description."
        );

        movie.setDurationMinutes(120);

        mockMvc.perform(
                        put(
                                "/api/admin/movies/{movieId}",
                                MOVIE_ID
                        )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(requestJson)
                )

                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.id").value(1)
                )

                .andExpect(
                        jsonPath("$.title")
                                .value("Arrival Updated")
                )

                .andExpect(
                        jsonPath("$.description")
                                .value(
                                        "Updated movie description."
                                )
                )

                .andExpect(
                        jsonPath("$.durationMinutes")
                                .value(120)
                );

        ArgumentCaptor<MovieRequest> captor =
                ArgumentCaptor.forClass(
                        MovieRequest.class
                );

        verify(movieService).update(
                eq(ADMIN_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        MovieRequest request = captor.getValue();

        assertEquals(
                "Arrival Updated",
                request.getTitle()
        );

        assertEquals(
                "Updated movie description.",
                request.getDescription()
        );

        assertEquals(
                120,
                request.getDurationMinutes()
        );

        assertEquals(
                Set.of(1L, 2L),
                request.getGenreIds()
        );
    }

    // Test 9: ADMIN deactivates a movie

    @Test
    void shouldDeactivateMovie()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        mockMvc.perform(
                        delete(
                                "/api/admin/movies/{movieId}",
                                MOVIE_ID
                        )
                )

                .andExpect(status().isNoContent())

                .andExpect(
                        content().string("")
                );

        verify(movieService).deactivate(
                ADMIN_ID,
                MOVIE_ID
        );
    }

    // Test 10: Reject blank movie title

    @Test
    void shouldRejectBlankMovieTitle()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        String invalidRequest = """
                {
                    "title": "",
                    "description": "Movie description.",
                    "releaseYear": 2016,
                    "durationMinutes": 116,
                    "genreIds": [1]
                }
                """;

        mockMvc.perform(
                        post("/api/admin/movies")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(invalidRequest)
                )

                .andExpect(
                        validationError("title")
                );

        verifyNoInteractions(movieService);
    }

    // Test 11: Reject invalid movie duration

    @Test
    void shouldRejectInvalidMovieDuration()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        String invalidRequest = """
                {
                    "title": "Arrival",
                    "description": "Movie description.",
                    "releaseYear": 2016,
                    "durationMinutes": 0,
                    "genreIds": [1]
                }
                """;

        mockMvc.perform(
                        post("/api/admin/movies")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(invalidRequest)
                )

                .andExpect(
                        validationError(
                                "durationMinutes"
                        )
                );

        verifyNoInteractions(movieService);
    }

    // Test 12: Reject empty genre list

    @Test
    void shouldRejectEmptyGenreIds()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        String invalidRequest = """
                {
                    "title": "Arrival",
                    "description": "Movie description.",
                    "releaseYear": 2016,
                    "durationMinutes": 116,
                    "genreIds": []
                }
                """;

        mockMvc.perform(
                        post("/api/admin/movies")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(invalidRequest)
                )

                .andExpect(
                        validationError("genreIds")
                );

        verifyNoInteractions(movieService);
    }

    // Test 13: Reject negative page number

    @Test
    void shouldRejectNegativePage()
            throws Exception {

        mockMvc.perform(
                        get("/api/movies")
                                .param("page", "-1")
                )

                .andExpect(
                        validationError("page")
                );

        verifyNoInteractions(movieService);
    }
}