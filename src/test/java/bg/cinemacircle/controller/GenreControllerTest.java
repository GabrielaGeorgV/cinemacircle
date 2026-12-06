package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.GenreRequest;
import bg.cinemacircle.dto.response.GenreResponse;
import bg.cinemacircle.exception.GlobalExceptionHandler;
import bg.cinemacircle.service.GenreService;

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

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class GenreControllerTest {

    private GenreService genreService;

    private MockMvc mockMvc;

    private LocalValidatorFactoryBean validator;

    private static final Long ADMIN_ID = 10L;

    private static final Long GENRE_ID = 1L;

    @BeforeEach
    void setUp() {

        SecurityContextHolder.clearContext();

        genreService = mock(GenreService.class);

        validator = new LocalValidatorFactoryBean();

        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new GenreController(genreService)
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

    // Create an authenticated test administrator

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

    // Create a sample GenreResponse

    private GenreResponse createGenreResponse(
            Long id,
            String name
    ) {

        GenreResponse response = new GenreResponse();

        response.setId(id);

        response.setName(name);

        return response;
    }

    // Create JSON request body

    private String genreJson(String name) {

        return """
                {
                    "name": "%s"
                }
                """.formatted(name);
    }

    // Common ApiError validation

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

    // Test 1: Get all genres

    @Test
    void shouldReturnAllGenres()
            throws Exception {

        GenreResponse drama =
                createGenreResponse(1L, "drama");

        GenreResponse comedy =
                createGenreResponse(2L, "comedy");

        when(genreService.getAll())
                .thenReturn(List.of(drama, comedy));

        mockMvc.perform(get("/api/genres"))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$").isArray())

                .andExpect(
                        jsonPath("$.length()").value(2)
                )

                .andExpect(
                        jsonPath("$[0].id").value(1)
                )

                .andExpect(
                        jsonPath("$[0].name").value("drama")
                )

                .andExpect(
                        jsonPath("$[1].id").value(2)
                )

                .andExpect(
                        jsonPath("$[1].name").value("comedy")
                );

        verify(genreService).getAll();
    }

    // Test 2: Empty genre list

    @Test
    void shouldReturnEmptyGenreList()
            throws Exception {

        when(genreService.getAll())
                .thenReturn(List.of());

        mockMvc.perform(get("/api/genres"))

                .andExpect(status().isOk())

                .andExpect(
                        content().json("[]")
                );

        verify(genreService).getAll();
    }

    // Test 3: ADMIN creates a genre

    @Test
    void shouldCreateGenre()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        GenreResponse response =
                createGenreResponse(
                        GENRE_ID,
                        "drama"
                );

        when(genreService.create(
                eq(ADMIN_ID),
                any(GenreRequest.class)
        )).thenReturn(response);

        mockMvc.perform(
                        post("/api/admin/genres")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(
                                        genreJson("drama")
                                )
                )

                .andExpect(status().isCreated())

                .andExpect(
                        jsonPath("$.id").value(1)
                )

                .andExpect(
                        jsonPath("$.name").value("drama")
                );

        ArgumentCaptor<GenreRequest> captor =
                ArgumentCaptor.forClass(
                        GenreRequest.class
                );

        verify(genreService).create(
                eq(ADMIN_ID),
                captor.capture()
        );

        GenreRequest request =
                captor.getValue();

        assertEquals(
                "drama",
                request.getName()
        );
    }

    // Test 4: ADMIN updates a genre

    @Test
    void shouldUpdateGenre()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        GenreResponse response =
                createGenreResponse(
                        GENRE_ID,
                        "science fiction"
                );

        when(genreService.update(
                eq(ADMIN_ID),
                eq(GENRE_ID),
                any(GenreRequest.class)
        )).thenReturn(response);

        mockMvc.perform(
                        put(
                                "/api/admin/genres/{genreId}",
                                GENRE_ID
                        )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(
                                        genreJson("science fiction")
                                )
                )

                .andExpect(status().isOk())

                .andExpect(
                        jsonPath("$.id").value(1)
                )

                .andExpect(
                        jsonPath("$.name")
                                .value("science fiction")
                );

        ArgumentCaptor<GenreRequest> captor =
                ArgumentCaptor.forClass(
                        GenreRequest.class
                );

        verify(genreService).update(
                eq(ADMIN_ID),
                eq(GENRE_ID),
                captor.capture()
        );

        GenreRequest request =
                captor.getValue();

        assertEquals(
                "science fiction",
                request.getName()
        );
    }

    // Test 5: ADMIN deletes a genre

    @Test
    void shouldDeleteGenre()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        mockMvc.perform(
                        delete(
                                "/api/admin/genres/{genreId}",
                                GENRE_ID
                        )
                )

                .andExpect(status().isNoContent())

                .andExpect(
                        content().string("")
                );

        verify(genreService).delete(
                ADMIN_ID,
                GENRE_ID
        );
    }

    // Test 6: Reject empty genre name on creation

    @Test
    void shouldRejectEmptyGenreNameOnCreate()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        mockMvc.perform(
                        post("/api/admin/genres")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(
                                        genreJson("")
                                )
                )

                .andExpect(
                        validationError("name")
                );

        verifyNoInteractions(genreService);
    }

    // Test 7: Reject whitespace-only genre name

    @Test
    void shouldRejectBlankGenreNameOnCreate()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        mockMvc.perform(
                        post("/api/admin/genres")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(
                                        genreJson("   ")
                                )
                )

                .andExpect(
                        validationError("name")
                );

        verifyNoInteractions(genreService);
    }

    // Test 8: Reject missing genre name

    @Test
    void shouldRejectMissingGenreName()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        mockMvc.perform(
                        post("/api/admin/genres")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content("{}")
                )

                .andExpect(
                        validationError("name")
                );

        verifyNoInteractions(genreService);
    }

    // Test 9: Reject genre name longer than 50 characters

    @Test
    void shouldRejectTooLongGenreNameOnCreate()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        String longName = "a".repeat(51);

        mockMvc.perform(
                        post("/api/admin/genres")

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(
                                        genreJson(longName)
                                )
                )

                .andExpect(
                        validationError("name")
                );

        verifyNoInteractions(genreService);
    }

    // Test 10: Reject blank name on update

    @Test
    void shouldRejectBlankGenreNameOnUpdate()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        mockMvc.perform(
                        put(
                                "/api/admin/genres/{genreId}",
                                GENRE_ID
                        )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(
                                        genreJson("   ")
                                )
                )

                .andExpect(
                        validationError("name")
                );

        verifyNoInteractions(genreService);
    }

    // Test 11: Reject too long name on update

    @Test
    void shouldRejectTooLongGenreNameOnUpdate()
            throws Exception {

        authenticateAdmin(ADMIN_ID);

        String longName = "a".repeat(51);

        mockMvc.perform(
                        put(
                                "/api/admin/genres/{genreId}",
                                GENRE_ID
                        )

                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )

                                .content(
                                        genreJson(longName)
                                )
                )

                .andExpect(
                        validationError("name")
                );

        verifyNoInteractions(genreService);
    }
}