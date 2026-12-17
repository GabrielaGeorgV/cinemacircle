package bg.cinemacircle.controller;

import bg.cinemacircle.config.ErrorResponses;
import bg.cinemacircle.dto.request.RatingRequest;
import bg.cinemacircle.dto.response.RatingResponse;
import bg.cinemacircle.service.RatingService;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Ratings", description = "Movie ratings from 1 to 10")
@RestController
@RequestMapping("/api/movies/{movieId}/ratings")
public class RatingController {

    private final RatingService service;

    public RatingController(RatingService service) {
        this.service = service;
    }

    @Operation(summary = "List the ratings of a movie")
    @SecurityRequirements
    @ErrorResponses.BadRequest
    @ErrorResponses.NotFound
    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<RatingResponse> getMovieRatings(
            @PathVariable("movieId") Long movieId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return service.getMovieRatings(movieId, page, size);
    }

    @Operation(summary = "Get my rating")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.NotFound
    @GetMapping("/me")
    @ResponseStatus(HttpStatus.OK)
    public RatingResponse getMyRating(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.getMyRating(currentUserId, movieId);
    }

    @Operation(summary = "Set or change my rating")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.NotFound
    @PutMapping("/me")
    @ResponseStatus(HttpStatus.OK)
    public RatingResponse setRating(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId,
            @Valid @RequestBody RatingRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.setRating(currentUserId, movieId, request);
    }

    @Operation(summary = "Delete my rating")
    @ErrorResponses.BadRequest
    @ErrorResponses.Unauthorized
    @ErrorResponses.NotFound
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMyRating(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.deleteMyRating(currentUserId, movieId);
    }
}
