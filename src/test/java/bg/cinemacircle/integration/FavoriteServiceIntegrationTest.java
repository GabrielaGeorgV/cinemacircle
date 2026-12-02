package bg.cinemacircle.integration;

import bg.cinemacircle.dto.response.FavoriteMovieResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FavoriteServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void addingTwiceKeepsOneRowAndTheFirstDate() {
        Long firstId = favoriteService.add(userId, movieId).getId();
        Instant added = favoriteService.getMyFavorites(userId, 0, 10).get(0).getAddedAt();

        FavoriteMovieResponse again = favoriteService.add(userId, movieId);

        assertEquals(firstId, again.getId());
        assertEquals(added, again.getAddedAt());
        assertEquals(1, countRows("favorite_movies"));
    }

    @Test
    void favoriteDoesNotNeedAWatchedMark() {
        favoriteService.add(userId, movieId);

        assertEquals(0, countRows("watched_movies"));
        assertEquals(0, countRows("watchlist_items"));
        assertEquals(1, favoriteService.getMyFavorites(userId, 0, 10).size());
    }

    @Test
    void listIsPersonalAndNewestFirst() {
        Long second = createMovie("Second movie");
        favoriteService.add(userId, movieId);
        favoriteService.add(userId, second);
        favoriteService.add(otherUserId, movieId);

        List<FavoriteMovieResponse> favorites = favoriteService.getMyFavorites(userId, 0, 10);

        assertEquals(2, favorites.size());
        assertEquals(second, favorites.get(0).getMovieId());
        assertEquals(1, favoriteService.getMyFavorites(otherUserId, 0, 10).size());
    }

    @Test
    void removingTouchesOnlyYourOwnFavorite() {
        favoriteService.add(userId, movieId);
        favoriteService.add(otherUserId, movieId);

        favoriteService.remove(adminId, movieId);
        favoriteService.remove(userId, movieId);
        favoriteService.remove(userId, movieId);

        assertEquals(1, countRows("favorite_movies"));
        assertEquals(1, favoriteService.getMyFavorites(otherUserId, 0, 10).size());
    }

    @Test
    void twoAddsAtTheSameTimeLeaveOneRow() throws Exception {
        for (int round = 0; round < 30; round++) {
            Long movie = createMovie("Round " + round);

            Throwable[] errors = runTogether(
                    () -> favoriteService.add(userId, movie),
                    () -> favoriteService.add(userId, movie));

            assertNull(errors[0]);
            assertNull(errors[1]);
            assertEquals(1, countRowsForMovie("favorite_movies", movie));
        }
    }
}
