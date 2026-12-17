package bg.cinemacircle.controller;

import bg.cinemacircle.config.ErrorResponses;
import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.dto.response.WatchedMovieResponse;
import bg.cinemacircle.service.WatchedService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Watched", description = "Watched movie history")
@RestController
@RequestMapping("/api/users/me/watched")
public class WatchedController {

    private final WatchedService service;

    public WatchedController(WatchedService service) {
        this.service = service;
    }

    @Operation(summary = "List my watched movies")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<WatchedMovieResponse> getAll(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.getMyHistory(currentUserId, page, size);
    }

    @Operation(summary = "Mark a movie as watched")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.NotFound
    @PutMapping("/{movieId}")
    @ResponseStatus(HttpStatus.OK)
    public WatchedMovieResponse markAsWatched(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId,
            @Valid @RequestBody WatchedRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.markAsWatched(currentUserId, movieId, request);
    }

    @Operation(summary = "Remove a movie from my watched list")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.NotFound
    @DeleteMapping("/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.remove(currentUserId, movieId);
    }
}