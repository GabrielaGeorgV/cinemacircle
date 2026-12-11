package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.GenreRequest;
import bg.cinemacircle.dto.response.GenreResponse;
import bg.cinemacircle.service.GenreService;

import jakarta.validation.Valid;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class GenreController {

    private final GenreService service;

    public GenreController(GenreService service) {
        this.service = service;
    }

    @GetMapping("/genres")
    public List<GenreResponse> getAll() {

        return service.getAll();
    }

    @PostMapping("/admin/genres")
    @ResponseStatus(HttpStatus.CREATED)
    public GenreResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody GenreRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.create(currentUserId, request);
    }

    @PutMapping("/admin/genres/{genreId}")
    public GenreResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("genreId") Long genreId,
            @Valid @RequestBody GenreRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.update(currentUserId, genreId, request);
    }

    @DeleteMapping("/admin/genres/{genreId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("genreId") Long genreId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.delete(currentUserId, genreId);
    }
}