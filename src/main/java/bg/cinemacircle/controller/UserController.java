package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.UpdateProfileRequest;
import bg.cinemacircle.dto.request.UserStatusRequest;
import bg.cinemacircle.dto.response.UserResponse;
import bg.cinemacircle.service.UserService;

import jakarta.validation.Valid;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping("/users/me")
    public UserResponse getProfile(
            @AuthenticationPrincipal Jwt jwt) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.getProfile(currentUserId);
    }

    @PutMapping("/users/me")
    public UserResponse updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.updateProfile(currentUserId, request);
    }

    @GetMapping("/admin/users")
    public List<UserResponse> getUsers(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.getUsers(currentUserId, page, size);
    }

    @PatchMapping("/admin/users/{userId}/status")
    public UserResponse setEnabled(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("userId") Long targetUserId,
            @Valid @RequestBody UserStatusRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.setEnabled(currentUserId, targetUserId, request);
    }
}