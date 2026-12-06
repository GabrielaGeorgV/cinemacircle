package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.request.MovieSearchRequest;
import bg.cinemacircle.dto.response.MovieResponse;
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

class MovieControllerTest {

    private MockMvc mockMvc;
    private MovieService service;
    private LocalValidatorFactoryBean validator;

    private static final Long ADMIN_ID = 4L;
    private static final Long MOVIE_ID = 1L;

    private static final String VALID_MOVIE_JSON = """
            {
                "title": "Arrival",
                "description": "A science fiction film.",
                "releaseYear": 2016,
                "durationMinutes": 116,
                "genreIds": [13]
            }
            """;

    @BeforeEach
    void setUp() {
        service = mock(MovieService.class);

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new MovieController(service))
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

    private void authenticateAsAdmin() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(ADMIN_ID.toString())
                .build();

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(
                        jwt,
                        List.of(
                                new SimpleGrantedAuthority("ROLE_ADMIN")
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    private MovieResponse movieResponse() {
        MovieResponse response = new MovieResponse();

        response.setId(MOVIE_ID);
        response.setTitle("Arrival");
        response.setDescription("A science fiction film.");
        response.setReleaseYear(2016);
        response.setDurationMinutes(116);
        response.setActive(true);

        return response;
    }

    // Test 1: Public movie catalog

    @Test
    void searchShouldReturnMovies() throws Exception {
        when(service.search(any(MovieSearchRequest.class)))
                .thenReturn(List.of(movieResponse()));

        mockMvc.perform(get("/api/movies")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("Arrival"));

        verify(service).search(any(MovieSearchRequest.class));
    }

    // Test 2: Movie search filters

    @Test
    void searchShouldPassFiltersToService() throws Exception {
        when(service.search(any(MovieSearchRequest.class)))
                .thenReturn(List.of(movieResponse()));

        mockMvc.perform(get("/api/movies")
                        .param("title", "Arrival")
                        .param("year", "2016")
                        .param("genreId", "13")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk());

        ArgumentCaptor<MovieSearchRequest> captor =
                ArgumentCaptor.forClass(MovieSearchRequest.class);

        verify(service).search(captor.capture());

        MovieSearchRequest request = captor.getValue();

        assertEquals("Arrival", request.getTitle());
        assertEquals(Integer.valueOf(2016), request.getYear());
        assertEquals(Long.valueOf(13), request.getGenreId());
        assertEquals(0, request.getPage());
        assertEquals(10, request.getSize());
    }

    // Test 3: Empty movie catalog

    @Test
    void searchShouldReturnEmptyList() throws Exception {
        when(service.search(any(MovieSearchRequest.class)))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/movies"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // Test 4: Top-rated movies

    @Test
    void topRatedShouldReturnMovies() throws Exception {
        when(service.getTopRated(0, 10))
                .thenReturn(List.of(movieResponse()));

        mockMvc.perform(get("/api/movies/top-rated")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Arrival"));

        verify(service).getTopRated(0, 10);
    }

    // Test 5: Default pagination

    @Test
    void topRatedShouldUseDefaultPagination() throws Exception {
        when(service.getTopRated(0, 10))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/movies/top-rated"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getTopRated(0, 10);
    }

    // Test 6: Get movie by ID

    @Test
    void getByIdShouldReturnMovie() throws Exception {
        when(service.getById(MOVIE_ID))
                .thenReturn(movieResponse());

        mockMvc.perform(get("/api/movies/{movieId}", MOVIE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Arrival"))
                .andExpect(jsonPath("$.releaseYear").value(2016))
                .andExpect(jsonPath("$.active").value(true));

        verify(service).getById(MOVIE_ID);
    }

    // Test 7: Create movie

    @Test
    void createShouldReturnCreatedMovie() throws Exception {
        authenticateAsAdmin();

        when(service.create(
                eq(ADMIN_ID),
                any(MovieRequest.class)
        )).thenReturn(movieResponse());

        mockMvc.perform(post("/api/admin/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_MOVIE_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Arrival"));

        ArgumentCaptor<MovieRequest> captor =
                ArgumentCaptor.forClass(MovieRequest.class);

        verify(service).create(eq(ADMIN_ID), captor.capture());

        MovieRequest request = captor.getValue();

        assertEquals("Arrival", request.getTitle());
        assertEquals(
                Integer.valueOf(2016),
                request.getReleaseYear()
        );
        assertEquals(
                Integer.valueOf(116),
                request.getDurationMinutes()
        );
        assertEquals(Set.of(13L), request.getGenreIds());
    }

    // Test 8: Update movie

    @Test
    void updateShouldReturnUpdatedMovie() throws Exception {
        authenticateAsAdmin();

        MovieResponse response = movieResponse();
        response.setTitle("Arrival updated");

        when(service.update(
                eq(ADMIN_ID),
                eq(MOVIE_ID),
                any(MovieRequest.class)
        )).thenReturn(response);

        String updateJson = """
                {
                    "title": "Arrival updated",
                    "description": "Updated description.",
                    "releaseYear": 2016,
                    "durationMinutes": 116,
                    "genreIds": [13]
                }
                """;

        mockMvc.perform(
                        put("/api/admin/movies/{movieId}", MOVIE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(updateJson)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(
                        jsonPath("$.title").value("Arrival updated")
                );

        ArgumentCaptor<MovieRequest> captor =
                ArgumentCaptor.forClass(MovieRequest.class);

        verify(service).update(
                eq(ADMIN_ID),
                eq(MOVIE_ID),
                captor.capture()
        );

        assertEquals(
                "Arrival updated",
                captor.getValue().getTitle()
        );
    }

    // Test 9: Deactivate movie

    @Test
    void deactivateShouldReturnNoContent() throws Exception {
        authenticateAsAdmin();

        mockMvc.perform(
                        delete("/api/admin/movies/{movieId}", MOVIE_ID)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).deactivate(ADMIN_ID, MOVIE_ID);
    }

    // Test 10: Reject invalid movie request

    @Test
    void createShouldRejectBlankTitle() throws Exception {
        authenticateAsAdmin();

        String invalidJson = """
                {
                    "title": "",
                    "releaseYear": 2016,
                    "durationMinutes": 116,
                    "genreIds": [13]
                }
                """;

        mockMvc.perform(post("/api/admin/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 11: Reject invalid duration

    @Test
    void createShouldRejectInvalidDuration() throws Exception {
        authenticateAsAdmin();

        String invalidJson = """
                {
                    "title": "Arrival",
                    "releaseYear": 2016,
                    "durationMinutes": 0,
                    "genreIds": [13]
                }
                """;

        mockMvc.perform(post("/api/admin/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 12: Reject movie without genres

    @Test
    void createShouldRejectEmptyGenres() throws Exception {
        authenticateAsAdmin();

        String invalidJson = """
                {
                    "title": "Arrival",
                    "releaseYear": 2016,
                    "durationMinutes": 116,
                    "genreIds": []
                }
                """;

        mockMvc.perform(post("/api/admin/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 13: Reject invalid search pagination

    @Test
    void searchShouldRejectInvalidPage() throws Exception {
        mockMvc.perform(get("/api/movies")
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}