package bg.cinemacircle.security;

import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.UserRepository;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtUserConverterTest {

    private UserRepository users;
    private JwtUserConverter converter;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        converter = new JwtUserConverter(users);
    }

    @Test
    void shouldAuthenticateActiveUser() {

        AppUser user = createUser(Role.USER, true);

        when(users.findById(2L))
                .thenReturn(Optional.of(user));

        JwtAuthenticationToken authentication =
                converter.convert(createJwt("2"));

        assertNotNull(authentication);
        assertEquals("2", authentication.getName());

        assertTrue(authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_USER")));
    }

    @Test
    void shouldAuthenticateAdmin() {

        AppUser user = createUser(Role.ADMIN, true);

        when(users.findById(2L))
                .thenReturn(Optional.of(user));

        JwtAuthenticationToken authentication =
                converter.convert(createJwt("2"));

        assertTrue(authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_ADMIN")));
    }

    @Test
    void shouldRejectDisabledUser() {

        AppUser user = createUser(Role.USER, false);

        when(users.findById(2L))
                .thenReturn(Optional.of(user));

        assertThrows(
                OAuth2AuthenticationException.class,
                () -> converter.convert(createJwt("2"))
        );
    }

    @Test
    void shouldRejectNonexistentUser() {

        when(users.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                OAuth2AuthenticationException.class,
                () -> converter.convert(createJwt("999"))
        );
    }

    @Test
    void shouldRejectInvalidSubject() {

        assertThrows(
                OAuth2AuthenticationException.class,
                () -> converter.convert(createJwt("invalid"))
        );

        verifyNoInteractions(users);
    }

    @Test
    void shouldRejectZeroUserId() {

        assertThrows(
                OAuth2AuthenticationException.class,
                () -> converter.convert(createJwt("0"))
        );

        verifyNoInteractions(users);
    }

    @Test
    void shouldRejectNegativeUserId() {

        assertThrows(
                OAuth2AuthenticationException.class,
                () -> converter.convert(createJwt("-1"))
        );

        verifyNoInteractions(users);
    }

    @Test
    void shouldUseCurrentRoleFromDatabase() {

        AppUser user = createUser(Role.USER, true);

        when(users.findById(2L))
                .thenReturn(Optional.of(user));

        Jwt jwt = createJwt("2");

        JwtAuthenticationToken firstAuthentication =
                converter.convert(jwt);

        assertTrue(firstAuthentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_USER")));

        user.setRole(Role.ADMIN);

        JwtAuthenticationToken secondAuthentication =
                converter.convert(jwt);

        assertTrue(secondAuthentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_ADMIN")));

        verify(users, times(2)).findById(2L);
    }

    private AppUser createUser(Role role, boolean enabled) {

        AppUser user = new AppUser();

        user.setRole(role);
        user.setEnabled(enabled);

        return user;
    }

    private Jwt createJwt(String subject) {

        Instant now = Instant.now();

        return Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .issuer("cinemacircle")
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build();
    }
}