package bg.cinemacircle.integration;

import bg.cinemacircle.dto.response.ReviewResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.exception.ForbiddenOperationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReviewServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void secondReviewForTheSameMovieIsRefused() {
        reviewService.create(userId, movieId, review("My first opinion"));

        assertThrows(ConflictException.class,
                () -> reviewService.create(userId, movieId, review("My second opinion")));

        assertEquals(1, countRows("reviews"));
    }

    @Test
    void differentUsersCanReviewTheSameMovie() {
        reviewService.create(userId, movieId, review("First user opinion"));
        reviewService.create(otherUserId, movieId, review("Second user opinion"));

        assertEquals(2, reviewService.getMovieReviews(movieId, 0, 10).size());
    }

    @Test
    void onlyTheAuthorCanEditAReview() {
        Long reviewId = reviewService.create(userId, movieId, review("Original opinion")).getId();

        assertThrows(ForbiddenOperationException.class,
                () -> reviewService.update(otherUserId, reviewId, review("Changed by someone")));
        assertThrows(ForbiddenOperationException.class,
                () -> reviewService.update(adminId, reviewId, review("Changed by the admin")));

        assertEquals("Original opinion",
                reviewService.getMyReviews(userId, 0, 10).get(0).getContent());
    }

    @Test
    void editingKeepsTheCreationDate() {
        Long reviewId = reviewService.create(userId, movieId, review("Original opinion")).getId();
        Instant created = reviewService.getMyReviews(userId, 0, 10).get(0).getCreatedAt();

        ReviewResponse updated = reviewService.update(userId, reviewId, review("Better opinion"));

        assertEquals("Better opinion", updated.getContent());
        assertEquals(created, reviewService.getMyReviews(userId, 0, 10).get(0).getCreatedAt());
    }

    @Test
    void authorOrAdminCanDeleteAReview() {
        Long first = reviewService.create(userId, movieId, review("First user opinion")).getId();
        Long second = reviewService.create(
                otherUserId, movieId, review("Second user opinion")).getId();

        assertThrows(ForbiddenOperationException.class,
                () -> reviewService.delete(otherUserId, first));
        reviewService.delete(adminId, first);
        reviewService.delete(otherUserId, second);

        assertEquals(0, countRows("reviews"));
    }

    @Test
    void twoReviewsAtTheSameTimeLeaveOneRow() throws Exception {
        for (int round = 0; round < 30; round++) {
            Long movie = createMovie("Round " + round);

            Throwable[] errors = runTogether(
                    () -> reviewService.create(userId, movie, review("First opinion")),
                    () -> reviewService.create(userId, movie, review("Second opinion")));

            assertEquals(1, countFailures(errors, ConflictException.class));
            assertEquals(1, countRowsForMovie("reviews", movie));
        }
    }
}
