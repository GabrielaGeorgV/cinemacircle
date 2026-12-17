package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.LoginRequest;
import bg.cinemacircle.dto.request.RegisterRequest;
import bg.cinemacircle.dto.response.AuthResponse;
import bg.cinemacircle.dto.response.UserResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.mapper.UserMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.UserRepository;
import bg.cinemacircle.security.JwtService;
import bg.cinemacircle.service.ServiceChecks;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import bg.cinemacircle.exception.InvalidRequestException;

class AuthServiceImplTest {

    private UserRepository users;
    private UserMapper mapper;
    private PasswordEncoder passwords;
    private JwtService tokens;
    private ServiceChecks checks;

    private AuthServiceImpl authService;

    private static final String EMAIL =
            "demo@example.test";

    private static final String PASSWORD =
            "CinemaTest123!";

    @BeforeEach
    void setUp() {

        users = mock(UserRepository.class);
        mapper = mock(UserMapper.class);
        tokens = mock(JwtService.class);
        checks = mock(ServiceChecks.class);

        passwords = new BCryptPasswordEncoder();

        authService = new AuthServiceImpl(
                users,
                mapper,
                passwords,
                tokens,
                checks
        );
    }

    @Test
    void shouldRegisterUserSuccessfully() {

        RegisterRequest request =
                createRegisterRequest(
                        "demo", EMAIL, PASSWORD
                );

        UserResponse expectedResponse =
                new UserResponse();

        when(users.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        when(mapper.toResponse(any(AppUser.class)))
                .thenReturn(expectedResponse);

        UserResponse response =
                authService.register(request);

        assertSame(expectedResponse, response);

        ArgumentCaptor<AppUser> captor =
                ArgumentCaptor.forClass(AppUser.class);

        verify(users).saveAndFlush(captor.capture());

        AppUser savedUser = captor.getValue();

        assertEquals("demo", savedUser.getUsername());
        assertEquals(EMAIL, savedUser.getEmail());
        assertEquals(Role.USER, savedUser.getRole());
        assertTrue(savedUser.isEnabled());

        assertNotEquals(
                PASSWORD,
                savedUser.getPasswordHash()
        );

        assertTrue(
                passwords.matches(
                        PASSWORD,
                        savedUser.getPasswordHash()
                )
        );

        verify(checks).validate(request);
    }

    @Test
    void shouldNormalizeUsernameAndEmail() {

        RegisterRequest request =
                createRegisterRequest(
                        "  DEMO  ",
                        "  DEMO@EXAMPLE.TEST  ",
                        PASSWORD
                );

        when(users.saveAndFlush(any(AppUser.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        authService.register(request);

        ArgumentCaptor<AppUser> captor =
                ArgumentCaptor.forClass(AppUser.class);

        verify(users).saveAndFlush(captor.capture());

        AppUser savedUser = captor.getValue();

        assertEquals("demo", savedUser.getUsername());
        assertEquals(EMAIL, savedUser.getEmail());
    }

    @Test
    void shouldRejectDuplicateEmail() {

        when(users.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(true);

        RegisterRequest request =
                createRegisterRequest(
                        "demo", EMAIL, PASSWORD
                );

        assertThrows(
                ConflictException.class,
                () -> authService.register(request)
        );

        verify(users, never())
                .saveAndFlush(any(AppUser.class));
    }

    @Test
    void shouldRejectDuplicateUsername() {

        when(users.existsByUsernameIgnoreCase("demo"))
                .thenReturn(true);

        RegisterRequest request =
                createRegisterRequest(
                        "demo", EMAIL, PASSWORD
                );

        assertThrows(
                ConflictException.class,
                () -> authService.register(request)
        );

        verify(users, never())
                .saveAndFlush(any(AppUser.class));
    }

    @Test
    void shouldHandleDatabaseConflict() {

        when(users.saveAndFlush(any(AppUser.class)))
                .thenThrow(
                        new DataIntegrityViolationException(
                                "Duplicate user"
                        )
                );

        RegisterRequest request =
                createRegisterRequest(
                        "demo", EMAIL, PASSWORD
                );

        assertThrows(
                ConflictException.class,
                () -> authService.register(request)
        );
    }

    @Test
    void shouldRejectPasswordLongerThan72Bytes() {

        RegisterRequest request =
                createRegisterRequest(
                        "demo",
                        EMAIL,
                        "a".repeat(73)
                );

        InvalidRequestException error = assertThrowsExactly(
                InvalidRequestException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "Password must fit in 72 UTF-8 bytes and contain no NUL",
                error.getMessage()
        );

        verify(users, never())
                .saveAndFlush(any(AppUser.class));
    }

    @Test
    void shouldRejectPasswordContainingNullCharacter() {

        RegisterRequest request =
                createRegisterRequest(
                        "demo",
                        EMAIL,
                        "CinemaTest\0Password"
                );

        InvalidRequestException error = assertThrowsExactly(
                InvalidRequestException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "Password must fit in 72 UTF-8 bytes and contain no NUL",
                error.getMessage()
        );

        verify(users, never())
                .saveAndFlush(any(AppUser.class));
    }

    @Test
    void shouldRejectEmailLongerThan254Characters() {

        String longEmail =
                "a".repeat(243) + "@example.test";

        RegisterRequest request =
                createRegisterRequest(
                        "demo",
                        longEmail,
                        PASSWORD
                );

        InvalidRequestException error = assertThrowsExactly(
                InvalidRequestException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "Email is too long",
                error.getMessage()
        );

        verify(users, never())
                .saveAndFlush(any(AppUser.class));
    }

    @Test
    void shouldLoginSuccessfully() {

        AppUser user = createUser(true);

        when(users.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        AuthResponse expectedResponse =
                new AuthResponse();

        expectedResponse.setAccessToken("test-jwt-token");
        expectedResponse.setTokenType("Bearer");
        expectedResponse.setExpiresIn(3600L);

        when(tokens.issueToken(2L))
                .thenReturn(expectedResponse);

        LoginRequest request =
                createLoginRequest(EMAIL, PASSWORD);

        AuthResponse response =
                authService.login(request);

        assertSame(expectedResponse, response);

        assertEquals(
                "test-jwt-token",
                response.getAccessToken()
        );

        assertEquals("Bearer", response.getTokenType());

        verify(tokens).issueToken(2L);
        verify(checks).validate(request);
    }

    @Test
    void shouldRejectWrongPassword() {

        AppUser user = createUser(true);

        when(users.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        LoginRequest request =
                createLoginRequest(
                        EMAIL,
                        "WrongPassword123!"
                );

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        verifyNoInteractions(tokens);
    }

    @Test
    void shouldRejectNonexistentUser() {

        when(users.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        LoginRequest request =
                createLoginRequest(EMAIL, PASSWORD);

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        verifyNoInteractions(tokens);
    }

    @Test
    void shouldRejectDisabledUser() {

        AppUser user = createUser(false);

        when(users.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        LoginRequest request =
                createLoginRequest(EMAIL, PASSWORD);

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        verifyNoInteractions(tokens);
    }

    private RegisterRequest createRegisterRequest(
            String username,
            String email,
            String password) {

        RegisterRequest request =
                new RegisterRequest();

        request.setUsername(username);
        request.setEmail(email);
        request.setPassword(password);

        return request;
    }

    private LoginRequest createLoginRequest(
            String email,
            String password) {

        LoginRequest request =
                new LoginRequest();

        request.setEmail(email);
        request.setPassword(password);

        return request;
    }

    private AppUser createUser(boolean enabled) {

        AppUser user = new AppUser();

        user.setId(2L);
        user.setUsername("demo");
        user.setEmail(EMAIL);

        user.setPasswordHash(
                passwords.encode(PASSWORD)
        );

        user.setRole(Role.USER);
        user.setEnabled(enabled);

        return user;
    }
}