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
import bg.cinemacircle.service.AuthService;
import bg.cinemacircle.service.ServiceChecks;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bg.cinemacircle.exception.InvalidRequestException;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository users;
    private final UserMapper mapper;
    private final PasswordEncoder passwords;
    private final JwtService tokens;
    private final ServiceChecks checks;
    private final String dummyHash;

    public AuthServiceImpl(
            UserRepository users,
            UserMapper mapper,
            PasswordEncoder passwords,
            JwtService tokens,
            ServiceChecks checks) {

        this.users = users;
        this.mapper = mapper;
        this.passwords = passwords;
        this.tokens = tokens;
        this.checks = checks;
        this.dummyHash = passwords.encode(
                UUID.randomUUID().toString()
        );
    }

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {

        checks.validate(request);

        String username = normalize(request.getUsername());
        String email = normalize(request.getEmail());
        String password = request.getPassword();

        if (!canHash(password)) {
            throw new InvalidRequestException(
                    "Password must fit in 72 UTF-8 bytes and contain no NUL"
            );
        }

        if (email.length() > 254) {
            throw new InvalidRequestException(
                    "Email is too long"
            );
        }

        if (users.existsByEmailIgnoreCase(email)
                || users.existsByUsernameIgnoreCase(username)) {

            throw new ConflictException(
                    "Username or email is already used"
            );
        }

        AppUser user = new AppUser();

        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwords.encode(password));
        user.setRole(Role.USER);
        user.setEnabled(true);

        try {
            return mapper.toResponse(users.saveAndFlush(user));

        } catch (DataIntegrityViolationException exception) {

            throw new ConflictException(
                    "Username or email is already used"
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {

        checks.validate(request);

        String password = request.getPassword();

        if (!canHash(password)) {
            throw new BadCredentialsException(
                    "Invalid credentials"
            );
        }

        AppUser user = users.findByEmailIgnoreCase(
                normalize(request.getEmail())
        ).orElse(null);

        String hash = user == null
                ? dummyHash
                : user.getPasswordHash();

        boolean matches = passwords.matches(password, hash);

        if (user == null || !matches || !user.isEnabled()) {
            throw new BadCredentialsException(
                    "Invalid credentials"
            );
        }

        return tokens.issueToken(user.getId());
    }

    private String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private boolean canHash(String password) {
        return password.indexOf(0) < 0
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}