package bg.cinemacircle.controller;

import bg.cinemacircle.dto.response.FavoriteMovieResponse;
import bg.cinemacircle.service.FavoriteService;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/favorites")
public class FavoriteController {

    private final FavoriteService service;

    public FavoriteController(FavoriteService service) {
        this.service = service;
    }

    @GetMapping
    public List<FavoriteMovieResponse> getAll(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.getMyFavorites(currentUserId, page, size);
    }

    @PutMapping("/{movieId}")
    public FavoriteMovieResponse add(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.add(currentUserId, movieId);
    }

    @DeleteMapping("/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.remove(currentUserId, movieId);
    }
}
