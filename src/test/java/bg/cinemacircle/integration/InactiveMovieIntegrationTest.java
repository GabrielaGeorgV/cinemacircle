package bg.cinemacircle.integration;

import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InactiveMovieIntegrationTest extends IntegrationTestBase {

    @Test
    void newRecordsForADeactivatedMovieAreRefused() {
        movieService.deactivate(adminId, movieId);

        assertThrows(ResourceNotFoundException.class,
                () -> ratingService.setRating(userId, movieId, rating(8)));
        assertThrows(ResourceNotFoundException.class,
                () -> reviewService.create(userId, movieId, review("Too late for this")));
        assertThrows(ResourceNotFoundException.class,
                () -> favoriteService.add(userId, movieId));
        assertThrows(ResourceNotFoundException.class,
                () -> watchlistService.add(userId, movieId));
        assertThrows(ResourceNotFoundException.class,
                () -> watchedService.markAsWatched(userId, movieId, new WatchedRequest()));
        assertThrows(ResourceNotFoundException.class,
                () -> reviewService.getMovieReviews(movieId, 0, 10));
    }

    @Test
    void personalListsStayReadableAndShowThatTheMovieIsInactive() {
        Long watched = createMovie("Watched movie");
        ratingService.setRating(userId, movieId, rating(8));
        reviewService.create(userId, movieId, review("Really good film"));
        favoriteService.add(userId, movieId);
        watchlistService.add(userId, movieId);
        watchedService.markAsWatched(userId, watched, new WatchedRequest());

        movieService.deactivate(adminId, movieId);
        movieService.deactivate(adminId, watched);

        assertEquals(8, ratingService.getMyRating(userId, movieId).getScore());
        assertEquals(1, reviewService.getMyReviews(userId, 0, 10).size());
        assertFalse(favoriteService.getMyFavorites(userId, 0, 10).get(0).isActive());
        assertFalse(watchlistService.getMyWatchlist(userId, 0, 10).get(0).isActive());
        assertFalse(watchedService.getMyHistory(userId, 0, 10).get(0).isActive());
    }

    @Test
    void ownRecordsCanStillBeRemoved() {
        Long watched = createMovie("Watched movie");
        ratingService.setRating(userId, movieId, rating(8));
        reviewService.create(userId, movieId, review("Really good film"));
        favoriteService.add(userId, movieId);
        watchlistService.add(userId, movieId);
        watchedService.markAsWatched(userId, watched, new WatchedRequest());
        movieService.deactivate(adminId, movieId);
        movieService.deactivate(adminId, watched);

        ratingService.deleteMyRating(userId, movieId);
        favoriteService.remove(userId, movieId);
        watchlistService.remove(userId, movieId);
        watchedService.remove(userId, watched);
        Long reviewId = reviewService.getMyReviews(userId, 0, 10).get(0).getId();
        reviewService.delete(userId, reviewId);

        assertEquals(0, countRows("ratings"));
        assertEquals(0, countRows("reviews"));
        assertEquals(0, countRows("favorite_movies"));
        assertEquals(0, countRows("watchlist_items"));
        assertEquals(0, countRows("watched_movies"));
    }
}
