package bg.cinemacircle.controller;

import bg.cinemacircle.config.ErrorResponses;
import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.request.MovieSearchRequest;
import bg.cinemacircle.dto.response.MovieResponse;
import bg.cinemacircle.service.MovieService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;

import jakarta.validation.Valid;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Movies", description = "Public movie catalog and movie administration")
@RestController
@RequestMapping("/api")
public class MovieController {

    private final MovieService service;

    public MovieController(MovieService service) {
        this.service = service;
    }

    @Operation(summary = "Search active movies")
    @SecurityRequirements
    @ErrorResponses.BadRequest
    @GetMapping("/movies")
    @ResponseStatus(HttpStatus.OK)
    public List<MovieResponse> search(
            @ParameterObject @Valid @ModelAttribute MovieSearchRequest request) {

        return service.search(request);
    }

    @Operation(summary = "Get the top rated movies (at least 5 ratings)")
    @SecurityRequirements
    @ErrorResponses.BadRequest
    @GetMapping("/movies/top-rated")
    @ResponseStatus(HttpStatus.OK)
    public List<MovieResponse> topRated(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return service.getTopRated(page, size);
    }

    @Operation(summary = "Get an active movie")
    @SecurityRequirements
    @ErrorResponses.BadRequest
    @ErrorResponses.NotFound
    @GetMapping("/movies/{movieId}")
    @ResponseStatus(HttpStatus.OK)
    public MovieResponse getById(
            @PathVariable("movieId") Long movieId) {

        return service.getById(movieId);
    }

    @Operation(summary = "Add a movie (admin)")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.Forbidden
    @ErrorResponses.NotFound
    @PostMapping("/admin/movies")
    @ResponseStatus(HttpStatus.CREATED)
    public MovieResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MovieRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.create(currentUserId, request);
    }

    @Operation(summary = "Update a movie (admin)")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.Forbidden
    @ErrorResponses.NotFound
    @PutMapping("/admin/movies/{movieId}")
    @ResponseStatus(HttpStatus.OK)
    public MovieResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId,
            @Valid @RequestBody MovieRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.update(currentUserId, movieId, request);
    }

    @Operation(summary = "Deactivate a movie (admin)")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.Forbidden
    @ErrorResponses.NotFound
    @DeleteMapping("/admin/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.deactivate(currentUserId, movieId);
    }
}