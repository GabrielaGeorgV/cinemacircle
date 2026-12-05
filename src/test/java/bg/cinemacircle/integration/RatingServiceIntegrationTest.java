package bg.cinemacircle.integration;

import bg.cinemacircle.dto.response.MovieResponse;
import bg.cinemacircle.dto.response.RatingResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RatingServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void firstRatingCreatesOneRow() {
        RatingResponse response = ratingService.setRating(userId, movieId, rating(8));

        assertEquals(8, response.getScore());
        assertEquals(userId, response.getUserId());
        assertEquals(1, countRows("ratings"));
    }

    @Test
    void secondRatingChangesTheSameRow() {
        Long firstId = ratingService.setRating(userId, movieId, rating(8)).getId();

        RatingResponse second = ratingService.setRating(userId, movieId, rating(5));

        assertEquals(firstId, second.getId());
        assertEquals(5, second.getScore());
        assertEquals(1, countRows("ratings"));
    }

    @Test
    void scoresOutsideOneToTenAreRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> ratingService.setRating(userId, movieId, rating(0)));
        assertThrows(IllegalArgumentException.class,
                () -> ratingService.setRating(userId, movieId, rating(11)));
        assertEquals(0, countRows("ratings"));
    }

    @Test
    void deletingARatingChangesTheAverage() {
        ratingService.setRating(userId, movieId, rating(8));
        ratingService.setRating(otherUserId, movieId, rating(4));
        assertEquals(6.0, movieService.getById(movieId).getAverageRating(), 0.001);

        ratingService.deleteMyRating(otherUserId, movieId);

        MovieResponse movie = movieService.getById(movieId);
        assertEquals(8.0, movie.getAverageRating(), 0.001);
        assertEquals(1, movie.getRatingCount());
    }

    @Test
    void adminCannotChangeAnotherUsersRating() {
        ratingService.setRating(userId, movieId, rating(8));

        ratingService.setRating(adminId, movieId, rating(1));
        ratingService.deleteMyRating(adminId, movieId);

        assertEquals(8, ratingService.getMyRating(userId, movieId).getScore());
        assertEquals(1, countRows("ratings"));
    }

    @Test
    void movieRatingsAreListedNewestFirst() {
        ratingService.setRating(userId, movieId, rating(8));
        ratingService.setRating(otherUserId, movieId, rating(4));
        ratingService.setRating(adminId, movieId, rating(6));

        List<RatingResponse> page = ratingService.getMovieRatings(movieId, 0, 2);

        assertEquals(2, page.size());
        assertEquals(adminId, page.get(0).getUserId());
        assertEquals(otherUserId, page.get(1).getUserId());
        assertEquals(userId, ratingService.getMovieRatings(movieId, 1, 2).get(0).getUserId());
    }

    @Test
    void twoFirstRatingsAtTheSameTimeLeaveOneRow() throws Exception {
        for (int round = 0; round < 30; round++) {
            Long movie = createMovie("Round " + round);

            Throwable[] errors = runTogether(
                    () -> ratingService.setRating(userId, movie, rating(8)),
                    () -> ratingService.setRating(userId, movie, rating(9)));

            assertNull(errors[0]);
            assertNull(errors[1]);
            assertEquals(1, countRowsForMovie("ratings", movie));
        }
    }
}
