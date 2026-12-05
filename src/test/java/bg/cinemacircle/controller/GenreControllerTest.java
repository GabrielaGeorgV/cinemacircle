package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.GenreRequest;
import bg.cinemacircle.dto.response.GenreResponse;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GenreControllerTest {

    private MockMvc mockMvc;
    private GenreService service;
    private LocalValidatorFactoryBean validator;

    private static final Long ADMIN_ID = 4L;
    private static final Long GENRE_ID = 13L;

    @BeforeEach
    void setUp() {
        service = mock(GenreService.class);

        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new GenreController(service))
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

    private GenreResponse genreResponse(Long id, String name) {
        GenreResponse response = new GenreResponse();

        response.setId(id);
        response.setName(name);

        return response;
    }

    // Test 1: Public genre list

    @Test
    void getAllShouldReturnGenres() throws Exception {
        when(service.getAll())
                .thenReturn(List.of(
                        genreResponse(1L, "action"),
                        genreResponse(7L, "drama")
                ));

        mockMvc.perform(get("/api/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("action"))
                .andExpect(jsonPath("$[1].id").value(7))
                .andExpect(jsonPath("$[1].name").value("drama"));

        verify(service).getAll();
    }

    // Test 2: Empty genre list

    @Test
    void getAllShouldReturnEmptyList() throws Exception {
        when(service.getAll())
                .thenReturn(List.of());

        mockMvc.perform(get("/api/genres"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(service).getAll();
    }

    // Test 3: Create genre

    @Test
    void createShouldReturnCreatedGenre() throws Exception {
        authenticateAsAdmin();

        when(service.create(
                eq(ADMIN_ID),
                any(GenreRequest.class)
        )).thenReturn(
                genreResponse(GENRE_ID, "demo-drama")
        );

        String json = """
                {
                    "name": "demo-drama"
                }
                """;

        mockMvc.perform(post("/api/admin/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(13))
                .andExpect(jsonPath("$.name").value("demo-drama"));

        ArgumentCaptor<GenreRequest> captor =
                ArgumentCaptor.forClass(GenreRequest.class);

        verify(service).create(
                eq(ADMIN_ID),
                captor.capture()
        );

        assertEquals(
                "demo-drama",
                captor.getValue().getName()
        );
    }

    // Test 4: Update genre

    @Test
    void updateShouldReturnUpdatedGenre() throws Exception {
        authenticateAsAdmin();

        when(service.update(
                eq(ADMIN_ID),
                eq(GENRE_ID),
                any(GenreRequest.class)
        )).thenReturn(
                genreResponse(GENRE_ID, "demo-science-fiction")
        );

        String json = """
                {
                    "name": "demo-science-fiction"
                }
                """;

        mockMvc.perform(
                        put("/api/admin/genres/{genreId}", GENRE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(13))
                .andExpect(
                        jsonPath("$.name")
                                .value("demo-science-fiction")
                );

        ArgumentCaptor<GenreRequest> captor =
                ArgumentCaptor.forClass(GenreRequest.class);

        verify(service).update(
                eq(ADMIN_ID),
                eq(GENRE_ID),
                captor.capture()
        );

        assertEquals(
                "demo-science-fiction",
                captor.getValue().getName()
        );
    }

    // Test 5: Delete genre

    @Test
    void deleteShouldReturnNoContent() throws Exception {
        authenticateAsAdmin();

        mockMvc.perform(
                        delete("/api/admin/genres/{genreId}", GENRE_ID)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(service).delete(ADMIN_ID, GENRE_ID);
    }

    // Test 6: Reject empty genre name

    @Test
    void createShouldRejectEmptyName() throws Exception {
        authenticateAsAdmin();

        String json = """
                {
                    "name": ""
                }
                """;

        mockMvc.perform(post("/api/admin/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 7: Reject blank genre name

    @Test
    void createShouldRejectBlankName() throws Exception {
        authenticateAsAdmin();

        String json = """
                {
                    "name": "   "
                }
                """;

        mockMvc.perform(post("/api/admin/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 8: Reject missing genre name

    @Test
    void createShouldRejectMissingName() throws Exception {
        authenticateAsAdmin();

        mockMvc.perform(post("/api/admin/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 9: Reject genre name longer than 50 characters

    @Test
    void createShouldRejectTooLongName() throws Exception {
        authenticateAsAdmin();

        String longName = "a".repeat(51);

        String json = """
                {
                    "name": "%s"
                }
                """.formatted(longName);

        mockMvc.perform(post("/api/admin/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 10: Reject invalid genre update

    @Test
    void updateShouldRejectBlankName() throws Exception {
        authenticateAsAdmin();

        String json = """
                {
                    "name": " "
                }
                """;

        mockMvc.perform(
                        put("/api/admin/genres/{genreId}", GENRE_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    // Test 11: Reject invalid genre ID

    @Test
    void deleteShouldRejectInvalidId() throws Exception {
        authenticateAsAdmin();

        mockMvc.perform(
                        delete("/api/admin/genres/invalid-id")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
