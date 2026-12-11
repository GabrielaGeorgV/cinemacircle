package bg.cinemacircle.controller;

import bg.cinemacircle.config.ErrorResponses;
import bg.cinemacircle.dto.request.LoginRequest;
import bg.cinemacircle.dto.request.RegisterRequest;
import bg.cinemacircle.dto.response.AuthResponse;
import bg.cinemacircle.dto.response.UserResponse;
import bg.cinemacircle.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication", description = "Registration and login")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @Operation(summary = "Register a new account")
    @SecurityRequirements
    @ErrorResponses.BadRequest
    @ErrorResponses.Conflict
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(
            @Valid @RequestBody RegisterRequest request
    ) {
        return auth.register(request);
    }

    @Operation(summary = "Log in and get a JWT access token")
    @SecurityRequirements
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @PostMapping("/login")
    @ResponseStatus(HttpStatus.OK)
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request
    ) {
        return auth.login(request);
    }
}