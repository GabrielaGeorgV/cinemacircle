package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.LoginRequest;
import bg.cinemacircle.dto.request.RegisterRequest;
import bg.cinemacircle.dto.response.AuthResponse;
import bg.cinemacircle.dto.response.UserResponse;

import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.exception.GlobalExceptionHandler;
import bg.cinemacircle.exception.InvalidRequestException;

import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.service.AuthService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AuthControllerTest {

    private AuthService authService;

    private MockMvc mockMvc;

    private LocalValidatorFactoryBean validator;

    @BeforeEach
    void setUp() {

        authService = mock(AuthService.class);

        validator = new LocalValidatorFactoryBean();

        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new AuthController(authService)
                )
                .setControllerAdvice(
                        new GlobalExceptionHandler()
                )
                .setValidator(validator)
                .build();
    }

    @AfterEach
    void tearDown() {
        validator.close();
    }

    private String validRegistrationJson() {

        return """
                {
                    "username": "testuser",
                    "email": "test@example.com",
                    "password": "Password123!"
                }
                """;
    }

    private String validLoginJson() {

        return """
                {
                    "email": "test@example.com",
                    "password": "Password123!"
                }
                """;
    }

    private UserResponse createUserResponse() {

        UserResponse response = new UserResponse();

        response.setId(1L);
        response.setUsername("testuser");
        response.setEmail("test@example.com");
        response.setRole(Role.USER);
        response.setEnabled(true);

        return response;
    }

    private AuthResponse createAuthResponse() {

        AuthResponse response = new AuthResponse();

        response.setAccessToken("test-jwt-token");
        response.setTokenType("Bearer");
        response.setExpiresIn(3600);

        return response;
    }

    // Test 1: Successful registration

    @Test
    void shouldRegisterUserSuccessfully() throws Exception {

        when(authService.register(
                any(RegisterRequest.class)
        )).thenReturn(createUserResponse());

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(validRegistrationJson())
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(
                        jsonPath("$.username").value("testuser")
                )
                .andExpect(
                        jsonPath("$.email")
                                .value("test@example.com")
                )
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(
                        jsonPath("$.passwordHash").doesNotExist()
                );

        verify(authService).register(
                any(RegisterRequest.class)
        );
    }

    // Test 2: Successful login

    @Test
    void shouldLoginSuccessfully() throws Exception {

        when(authService.login(
                any(LoginRequest.class)
        )).thenReturn(createAuthResponse());

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(validLoginJson())
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.accessToken")
                                .value("test-jwt-token")
                )
                .andExpect(
                        jsonPath("$.tokenType").value("Bearer")
                )
                .andExpect(
                        jsonPath("$.expiresIn").value(3600)
                );

        verify(authService).login(
                any(LoginRequest.class)
        );
    }

    // Test 3: Registration conflict

    @Test
    void shouldReturnConflictForDuplicateUser()
            throws Exception {

        when(authService.register(
                any(RegisterRequest.class)
        )).thenThrow(
                new ConflictException(
                        "Username or email is already used"
                )
        );

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(validRegistrationJson())
                )
                .andExpect(status().isConflict())
                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON
                        )
                )
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(
                        jsonPath("$.message").value(
                                "Username or email is already used"
                        )
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    // Test 4: Invalid registration email

    @Test
    void shouldRejectInvalidEmail() throws Exception {

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "username": "testuser",
                                            "email": "invalid-email",
                                            "password": "Password123!"
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(
                        jsonPath("$.error").value("Bad Request")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value("Validation failed")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors.email").isNotEmpty()
                );

        verifyNoInteractions(authService);
    }

    // Test 5: Blank username

    @Test
    void shouldRejectBlankUsername() throws Exception {

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "username": "",
                                            "email": "test@example.com",
                                            "password": "Password123!"
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(
                        jsonPath("$.message")
                                .value("Validation failed")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors.username")
                                .isNotEmpty()
                );

        verifyNoInteractions(authService);
    }

    // Test 6: Short password

    @Test
    void shouldRejectShortPassword() throws Exception {

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "username": "testuser",
                                            "email": "test@example.com",
                                            "password": "123"
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(
                        jsonPath("$.message")
                                .value("Validation failed")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors.password")
                                .isNotEmpty()
                );

        verifyNoInteractions(authService);
    }

    // Test 7: Invalid credentials

    @Test
    void shouldRejectInvalidCredentials()
            throws Exception {

        when(authService.login(
                any(LoginRequest.class)
        )).thenThrow(
                new BadCredentialsException(
                        "Invalid credentials"
                )
        );

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(validLoginJson())
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(
                        jsonPath("$.error").value("Unauthorized")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value("Invalid credentials")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/login")
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    // Test 8: Invalid request from service layer

    @Test
    void shouldReturnBadRequestForInvalidServiceInput()
            throws Exception {

        when(authService.register(
                any(RegisterRequest.class)
        )).thenThrow(
                new InvalidRequestException(
                        "Password must fit in 72 UTF-8 bytes and contain no NUL"
                )
        );

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(validRegistrationJson())
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(
                        jsonPath("$.error").value("Bad Request")
                )
                .andExpect(
                        jsonPath("$.message").value(
                                "Password must fit in 72 UTF-8 bytes and contain no NUL"
                        )
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    // Test 9: Unexpected IllegalArgumentException

    @Test
    void shouldReturnInternalServerErrorForUnexpectedException()
            throws Exception {

        when(authService.register(
                any(RegisterRequest.class)
        )).thenThrow(
                new IllegalArgumentException(
                        "Internal implementation details"
                )
        );

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(validRegistrationJson())
                )
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(
                        jsonPath("$.error")
                                .value("Internal Server Error")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value("Unexpected server error")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isMap()
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    // Test 10: Malformed JSON

    @Test
    void shouldRejectMalformedJson() throws Exception {

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("{\"username\":")
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(
                        jsonPath("$.message")
                                .value("Missing or invalid JSON body")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );

        verifyNoInteractions(authService);
    }

    // Test 11: Missing request body

    @Test
    void shouldRejectMissingRequestBody() throws Exception {

        mockMvc.perform(
                        post("/api/auth/login")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(
                        jsonPath("$.message")
                                .value("Missing or invalid JSON body")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/login")
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );

        verifyNoInteractions(authService);
    }

    // Test 12: Multiple invalid fields

    @Test
    void shouldReturnAllInvalidFields() throws Exception {

        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "username": "",
                                            "email": "bad",
                                            "password": "123"
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(
                        jsonPath("$.error").value("Bad Request")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value("Validation failed")
                )
                .andExpect(
                        jsonPath("$.path")
                                .value("/api/auth/register")
                )
                .andExpect(
                        jsonPath("$.fieldErrors.username")
                                .isNotEmpty()
                )
                .andExpect(
                        jsonPath("$.fieldErrors.email")
                                .isNotEmpty()
                )
                .andExpect(
                        jsonPath("$.fieldErrors.password")
                                .isNotEmpty()
                );

        verifyNoInteractions(authService);
    }
}