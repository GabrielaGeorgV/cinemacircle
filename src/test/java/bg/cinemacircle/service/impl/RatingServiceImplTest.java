package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.RatingRequest;
import bg.cinemacircle.dto.response.RatingResponse;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.mapper.RatingMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.Rating;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.RatingRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RatingServiceImplTest extends ServiceUnitTestBase {
    private final RatingRepository ratingRepository = mock(RatingRepository.class);
    private final RatingServiceImpl service =
            new RatingServiceImpl(ratingRepository, new RatingMapper(), checks);

    @Test
    void firstRatingCreatesNewRecord() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        when(ratingRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());
        when(ratingRepository.saveAndFlush(any(Rating.class)))
                .thenAnswer(call -> call.getArgument(0));

        RatingResponse response = service.setRating(1L, 5L, request(8));

        assertEquals(8, response.getScore());
        assertEquals(1L, response.getUserId());
        assertEquals(5L, response.getMovieId());
    }

    @Test
    void secondRatingChangesTheExistingRecord() {
        AppUser user = givenUser(1L, Role.USER);
        Movie movie = givenMovie(5L);
        Rating existing = new Rating();
        existing.setId(7L);
        existing.setUser(user);
        existing.setMovie(movie);
        existing.setScore(3);
        when(ratingRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.of(existing));
        when(ratingRepository.saveAndFlush(existing)).thenReturn(existing);

        RatingResponse response = service.setRating(1L, 5L, request(9));

        assertEquals(7L, response.getId());
        assertEquals(9, existing.getScore());
        verify(ratingRepository).saveAndFlush(existing);
    }

    @Test
    void unknownMovieStopsBeforeAnyRatingIsTouched() {
        givenUser(1L, Role.USER);
        when(movieRepository.findByIdForUpdate(5L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.setRating(1L, 5L, request(8)));
        verifyNoInteractions(ratingRepository);
    }

    @Test
    void invalidScoreStopsBeforeAnyRatingIsTouched() {
        givenUser(1L, Role.USER);
        givenMovie(5L);

        assertThrows(IllegalArgumentException.class,
                () -> service.setRating(1L, 5L, request(11)));
        verifyNoInteractions(ratingRepository);
    }

    @Test
    void deletingOwnRatingRemovesIt() {
        AppUser user = givenUser(1L, Role.USER);
        Movie movie = givenMovie(5L);
        Rating existing = new Rating();
        existing.setUser(user);
        existing.setMovie(movie);
        when(ratingRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.of(existing));

        service.deleteMyRating(1L, 5L);

        verify(ratingRepository).delete(existing);
    }

    @Test
    void deletingMissingRatingDoesNothing() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        when(ratingRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());

        service.deleteMyRating(1L, 5L);

        verify(ratingRepository, never()).delete(any(Rating.class));
    }

    private RatingRequest request(int score) {
        RatingRequest request = new RatingRequest();
        request.setScore(score);
        return request;
    }
}
