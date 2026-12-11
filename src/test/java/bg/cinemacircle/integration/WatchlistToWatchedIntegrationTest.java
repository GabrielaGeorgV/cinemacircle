package bg.cinemacircle.integration;

import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.dto.response.WatchedMovieResponse;
import bg.cinemacircle.exception.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatchlistToWatchedIntegrationTest extends IntegrationTestBase {

    @Test
    void watchlistThenWatchedThenRating() {
        watchlistService.add(userId, movieId);
        watchedService.markAsWatched(userId, movieId, new WatchedRequest());
        ratingService.setRating(userId, movieId, rating(9));

        assertEquals(0, watchlistService.getMyWatchlist(userId, 0, 10).size());
        assertEquals(1, watchedService.getMyHistory(userId, 0, 10).size());
        assertEquals(9.0, movieService.getById(movieId).getAverageRating(), 0.001);
    }

    @Test
    void markingMovesOnlyThisMovieOfThisUser() {
        Long second = createMovie("Second movie");
        watchlistService.add(userId, movieId);
        watchlistService.add(userId, second);
        watchlistService.add(otherUserId, movieId);

        watchedService.markAsWatched(userId, movieId, new WatchedRequest());

        assertEquals(1, countRows("watched_movies"));
        assertEquals(1, countRowsForMovie("watchlist_items", second));
        assertEquals(1, watchlistService.getMyWatchlist(otherUserId, 0, 10).size());
        assertEquals(1, watchlistService.getMyWatchlist(userId, 0, 10).size());
    }

    @Test
    void movieThatIsNotInTheWatchlistCanBeMarkedToo() {
        WatchedMovieResponse response =
                watchedService.markAsWatched(userId, movieId, new WatchedRequest());

        assertEquals(movieId, response.getMovieId());
        assertEquals(1, countRows("watched_movies"));
    }

    @Test
    void markingAgainKeepsTheFirstDate() {
        Instant first = Instant.parse("2025-03-01T10:15:30Z");
        Long watchedId = watchedService.markAsWatched(userId, movieId, watchedOn(first)).getId();

        WatchedMovieResponse again = watchedService.markAsWatched(
                userId, movieId, watchedOn(Instant.parse("2026-01-01T00:00:00Z")));

        assertEquals(watchedId, again.getId());
        assertEquals(first, again.getWatchedAt());
        assertEquals(1, countRows("watched_movies"));
    }

    @Test
    void watchDateInTheFutureIsRefused() {
        watchlistService.add(userId, movieId);

        assertThrows(IllegalArgumentException.class, () -> watchedService.markAsWatched(
                userId, movieId, watchedOn(Instant.now().plusSeconds(3600))));

        assertEquals(0, countRows("watched_movies"));
        assertEquals(1, countRows("watchlist_items"));
    }

    @Test
    void watchedMovieCannotGoBackToTheWatchlist() {
        watchedService.markAsWatched(userId, movieId, new WatchedRequest());

        assertThrows(ConflictException.class, () -> watchlistService.add(userId, movieId));
        assertEquals(0, countRows("watchlist_items"));

        watchedService.remove(userId, movieId);
        watchlistService.add(userId, movieId);
        assertEquals(1, countRows("watchlist_items"));
    }

    @Test
    void removingTheWatchedMarkKeepsRatingReviewAndFavorite() {
        watchedService.markAsWatched(userId, movieId, new WatchedRequest());
        ratingService.setRating(userId, movieId, rating(8));
        reviewService.create(userId, movieId, review("Really good film"));
        favoriteService.add(userId, movieId);

        watchedService.remove(userId, movieId);

        assertEquals(0, countRows("watched_movies"));
        assertEquals(0, countRows("watchlist_items"));
        assertEquals(1, countRows("ratings"));
        assertEquals(1, countRows("reviews"));
        assertEquals(1, countRows("favorite_movies"));
    }

    @Test
    void failedRemovalFromTheWatchlistCancelsTheWatchedRecord() {
        watchlistService.add(userId, movieId);
        jdbc.execute("create function fail_delete() returns trigger language plpgsql as $$ "
                + "begin raise exception 'forced failure, watched rows %', "
                + "(select count(*) from watched_movies); end $$");
        jdbc.execute("create trigger watchlist_delete_fails before delete on watchlist_items "
                + "for each row execute function fail_delete()");
        try {
            DataAccessException error = assertThrows(DataAccessException.class,
                    () -> watchedService.markAsWatched(userId, movieId, new WatchedRequest()));

            assertTrue(error.getMostSpecificCause().getMessage()
                    .contains("forced failure, watched rows 1"));
            assertEquals(0, countRows("watched_movies"));
            assertEquals(1, countRows("watchlist_items"));
        } finally {
            jdbc.execute("drop trigger watchlist_delete_fails on watchlist_items");
            jdbc.execute("drop function fail_delete()");
        }
    }

    @Test
    void addingAndMarkingAtTheSameTimeNeverLeaveTheMovieInBothLists() throws Exception {
        for (int round = 0; round < 30; round++) {
            Long movie = createMovie("Round " + round);

            Throwable[] errors = runTogether(
                    () -> watchlistService.add(userId, movie),
                    () -> watchedService.markAsWatched(userId, movie, new WatchedRequest()));

            assertNull(errors[1]);
            assertTrue(countFailures(errors, ConflictException.class) <= 1);
            assertEquals(1, countRowsForMovie("watched_movies", movie));
            assertEquals(0, countRowsForMovie("watchlist_items", movie));
        }
    }

    @Test
    void twoWatchlistAddsAtTheSameTimeLeaveOneRow() throws Exception {
        for (int round = 0; round < 30; round++) {
            Long movie = createMovie("Round " + round);

            Throwable[] errors = runTogether(
                    () -> watchlistService.add(userId, movie),
                    () -> watchlistService.add(userId, movie));

            assertNull(errors[0]);
            assertNull(errors[1]);
            assertEquals(1, countRowsForMovie("watchlist_items", movie));
        }
    }
}
