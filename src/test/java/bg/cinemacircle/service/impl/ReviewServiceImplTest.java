package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.ReviewRequest;
import bg.cinemacircle.dto.response.ReviewResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.exception.ForbiddenOperationException;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.mapper.ReviewMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.Review;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.ReviewRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewServiceImplTest extends ServiceUnitTestBase {
    private final ReviewRepository reviewRepository = mock(ReviewRepository.class);
    private final ReviewServiceImpl service =
            new ReviewServiceImpl(reviewRepository, new ReviewMapper(), checks);

    @Test
    void newReviewIsTrimmedAndGetsCreationDate() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        when(reviewRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());
        when(reviewRepository.saveAndFlush(any(Review.class)))
                .thenAnswer(call -> call.getArgument(0));

        ReviewResponse response = service.create(1L, 5L, request("  Really great film  "));

        assertEquals("Really great film", response.getContent());
        assertEquals(1L, response.getAuthorId());
        assertEquals("Movie 5", response.getMovieTitle());
        assertNotNull(response.getCreatedAt());
        assertFalse(response.getCreatedAt().isAfter(Instant.now()));
    }

    @Test
    void secondReviewForTheSameMovieIsRefused() {
        AppUser user = givenUser(1L, Role.USER);
        Movie movie = givenMovie(5L);
        when(reviewRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.of(reviewOf(user, movie)));

        assertThrows(ConflictException.class,
                () -> service.create(1L, 5L, request("Another opinion here")));
        verify(reviewRepository, never()).saveAndFlush(any(Review.class));
    }

    @Test
    void tooShortReviewIsRefused() {
        givenUser(1L, Role.USER);
        givenMovie(5L);

        assertThrows(IllegalArgumentException.class,
                () -> service.create(1L, 5L, request("   short   ")));
        verify(reviewRepository, never()).saveAndFlush(any(Review.class));
    }

    @Test
    void authorEditsTheContentButNotTheDate() {
        AppUser author = givenUser(1L, Role.USER);
        Review review = reviewOf(author, givenMovie(5L));
        Instant created = review.getCreatedAt();
        when(reviewRepository.findById(9L)).thenReturn(Optional.of(review));
        when(reviewRepository.saveAndFlush(review)).thenReturn(review);

        ReviewResponse response = service.update(1L, 9L, request("  A new opinion  "));

        assertEquals("A new opinion", response.getContent());
        assertEquals(created, response.getCreatedAt());
    }

    @Test
    void onlyTheAuthorCanEdit() {
        AppUser author = givenUser(1L, Role.USER);
        givenUser(2L, Role.USER);
        givenUser(3L, Role.ADMIN);
        Review review = reviewOf(author, givenMovie(5L));
        when(reviewRepository.findById(9L)).thenReturn(Optional.of(review));

        assertThrows(ForbiddenOperationException.class,
                () -> service.update(2L, 9L, request("Changed by someone")));
        assertThrows(ForbiddenOperationException.class,
                () -> service.update(3L, 9L, request("Changed by the admin")));
        assertEquals("Original review text", review.getContent());
        verify(reviewRepository, never()).saveAndFlush(any(Review.class));
    }

    @Test
    void authorAndAdminCanDelete() {
        AppUser author = givenUser(1L, Role.USER);
        givenUser(3L, Role.ADMIN);
        Review review = reviewOf(author, givenMovie(5L));
        when(reviewRepository.findById(9L)).thenReturn(Optional.of(review));

        service.delete(1L, 9L);
        service.delete(3L, 9L);

        verify(reviewRepository, times(2)).delete(review);
    }

    @Test
    void otherUserCannotDelete() {
        AppUser author = givenUser(1L, Role.USER);
        givenUser(2L, Role.USER);
        Review review = reviewOf(author, givenMovie(5L));
        when(reviewRepository.findById(9L)).thenReturn(Optional.of(review));

        assertThrows(ForbiddenOperationException.class, () -> service.delete(2L, 9L));
        verify(reviewRepository, never()).delete(any(Review.class));
    }

    @Test
    void missingReviewIsNotFound() {
        givenUser(1L, Role.USER);
        when(reviewRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(1L, 9L));
        assertThrows(ResourceNotFoundException.class,
                () -> service.update(1L, 9L, request("Valid review text")));
    }

    private Review reviewOf(AppUser author, Movie movie) {
        Review review = new Review();
        review.setId(9L);
        review.setUser(author);
        review.setMovie(movie);
        review.setContent("Original review text");
        review.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        return review;
    }

    private ReviewRequest request(String content) {
        ReviewRequest request = new ReviewRequest();
        request.setContent(content);
        return request;
    }
}
