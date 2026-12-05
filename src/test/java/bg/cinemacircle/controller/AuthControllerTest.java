package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.LoginRequest;
import bg.cinemacircle.dto.request.RegisterRequest;
import bg.cinemacircle.dto.response.AuthResponse;
import bg.cinemacircle.dto.response.UserResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.service.AuthService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest {

    private MockMvc mockMvc;
    private AuthService auth;

    private static final String VALID_REGISTER = """
            {
                "username": "demo",
                "email": "demo@example.test",
                "password": "CinemaTest123!"
            }
            """;

    private static final String VALID_LOGIN = """
            {
                "email": "demo@example.test",
                "password": "CinemaTest123!"
            }
            """;

    @BeforeEach
    void setUp() {

        auth = mock(AuthService.class);

        LocalValidatorFactoryBean validator =
                new LocalValidatorFactoryBean();

        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthController(auth))
                .setValidator(validator)
                .build();
    }

    @Test
    void shouldRegisterSuccessfully() throws Exception {

        UserResponse response = new UserResponse();

        when(auth.register(any(RegisterRequest.class)))
                .thenReturn(response);

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_REGISTER))
                .andExpect(status().isCreated());

        verify(auth).register(any(RegisterRequest.class));
    }

    @Test
    void shouldLoginSuccessfully() throws Exception {

        AuthResponse response = new AuthResponse();

        response.setAccessToken("test-jwt-token");
        response.setTokenType("Bearer");
        response.setExpiresIn(3600L);

        when(auth.login(any(LoginRequest.class)))
                .thenReturn(response);

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_LOGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken")
                        .value("test-jwt-token"))
                .andExpect(jsonPath("$.tokenType")
                        .value("Bearer"))
                .andExpect(jsonPath("$.expiresIn")
                        .value(3600));
    }

    @Test
    void shouldRejectDuplicateRegistration() throws Exception {

        when(auth.register(any(RegisterRequest.class)))
                .thenThrow(new ConflictException(
                        "Username or email is already used"));

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_REGISTER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Username or email is already used"));
    }

    @Test
    void shouldRejectInvalidEmail() throws Exception {

        String request = """
                {
                    "username": "demo",
                    "email": "invalid-email",
                    "password": "CinemaTest123!"
                }
                """;

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(auth);
    }

    @Test
    void shouldRejectBlankUsername() throws Exception {

        String request = """
                {
                    "username": "",
                    "email": "demo@example.test",
                    "password": "CinemaTest123!"
                }
                """;

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(auth);
    }

    @Test
    void shouldRejectShortPassword() throws Exception {

        String request = """
                {
                    "username": "demo",
                    "email": "demo@example.test",
                    "password": "123"
                }
                """;

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(auth);
    }

    @Test
    void shouldRejectInvalidCredentials() throws Exception {

        when(auth.login(any(LoginRequest.class)))
                .thenThrow(new BadCredentialsException(
                        "Invalid credentials"));

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_LOGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error")
                        .value("Unauthorized"))
                .andExpect(jsonPath("$.message")
                        .value("Invalid credentials"));
    }

    @Test
    void shouldHandleIllegalArgumentException() throws Exception {

        when(auth.register(any(RegisterRequest.class)))
                .thenThrow(new IllegalArgumentException(
                        "Invalid registration data"));

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_REGISTER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error")
                        .value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Invalid registration data"));
    }
}