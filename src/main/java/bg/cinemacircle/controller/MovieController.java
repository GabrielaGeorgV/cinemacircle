package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.request.MovieSearchRequest;
import bg.cinemacircle.dto.response.MovieResponse;
import bg.cinemacircle.service.MovieService;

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

@RestController
@RequestMapping("/api")
public class MovieController {

    private final MovieService service;

    public MovieController(MovieService service) {
        this.service = service;
    }

    @GetMapping("/movies")
    public List<MovieResponse> search(
            @Valid @ModelAttribute MovieSearchRequest request) {

        return service.search(request);
    }

    @GetMapping("/movies/top-rated")
    public List<MovieResponse> topRated(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return service.getTopRated(page, size);
    }

    @GetMapping("/movies/{movieId}")
    public MovieResponse getById(
            @PathVariable("movieId") Long movieId) {

        return service.getById(movieId);
    }

    @PostMapping("/admin/movies")
    @ResponseStatus(HttpStatus.CREATED)
    public MovieResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MovieRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.create(currentUserId, request);
    }

    @PutMapping("/admin/movies/{movieId}")
    public MovieResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId,
            @Valid @RequestBody MovieRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.update(currentUserId, movieId, request);
    }

    @DeleteMapping("/admin/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.deactivate(currentUserId, movieId);
    }
}