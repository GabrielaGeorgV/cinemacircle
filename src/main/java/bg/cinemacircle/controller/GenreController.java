package bg.cinemacircle.controller;

import bg.cinemacircle.config.ErrorResponses;
import bg.cinemacircle.dto.request.GenreRequest;
import bg.cinemacircle.dto.response.GenreResponse;
import bg.cinemacircle.service.GenreService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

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

@Tag(name = "Genres", description = "Public genre list and genre administration")
@RestController
@RequestMapping("/api")
public class GenreController {

    private final GenreService service;

    public GenreController(GenreService service) {
        this.service = service;
    }

    @Operation(summary = "List all genres")
    @SecurityRequirements
    @GetMapping("/genres")
    public List<GenreResponse> getAll() {

        return service.getAll();
    }

    @Operation(summary = "Add a genre (admin)")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.Forbidden
    @ErrorResponses.Conflict
    @PostMapping("/admin/genres")
    @ResponseStatus(HttpStatus.CREATED)
    public GenreResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody GenreRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.create(currentUserId, request);
    }

    @Operation(summary = "Rename a genre (admin)")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.Forbidden
    @ErrorResponses.NotFound
    @ErrorResponses.Conflict
    @PutMapping("/admin/genres/{genreId}")
    @ResponseStatus(HttpStatus.OK)
    public GenreResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("genreId") Long genreId,
            @Valid @RequestBody GenreRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.update(currentUserId, genreId, request);
    }

    @Operation(summary = "Delete an unused genre (admin)")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.Forbidden
    @ErrorResponses.NotFound
    @ErrorResponses.Conflict
    @DeleteMapping("/admin/genres/{genreId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("genreId") Long genreId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.delete(currentUserId, genreId);
    }
}