package bg.cinemacircle.controller;

import bg.cinemacircle.dto.request.ReviewRequest;
import bg.cinemacircle.dto.response.ReviewResponse;
import bg.cinemacircle.service.ReviewService;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    @GetMapping("/movies/{movieId}/reviews")
    public List<ReviewResponse> getMovieReviews(
            @PathVariable("movieId") Long movieId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return service.getMovieReviews(movieId, page, size);
    }

    @GetMapping("/users/me/reviews")
    public List<ReviewResponse> getMyReviews(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.getMyReviews(currentUserId, page, size);
    }

    @PostMapping("/movies/{movieId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("movieId") Long movieId,
            @Valid @RequestBody ReviewRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.create(currentUserId, movieId, request);
    }

    @PutMapping("/reviews/{reviewId}")
    public ReviewResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") Long reviewId,
            @Valid @RequestBody ReviewRequest request) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        return service.update(currentUserId, reviewId, request);
    }

    @DeleteMapping("/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("reviewId") Long reviewId) {

        Long currentUserId = Long.valueOf(jwt.getSubject());

        service.delete(currentUserId, reviewId);
    }
}