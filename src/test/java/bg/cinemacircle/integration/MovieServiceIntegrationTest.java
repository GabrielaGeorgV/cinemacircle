package bg.cinemacircle.integration;

import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.request.MovieSearchRequest;
import bg.cinemacircle.dto.response.MovieResponse;
import bg.cinemacircle.exception.ForbiddenOperationException;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.model.enums.Role;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bg.cinemacircle.exception.InvalidRequestException;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

class MovieServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void searchFiltersByTitleYearGenreAndScore() {
        Long scienceFiction = genreId("science-fiction");
        Long comedy = genreId("comedy");
        Long matrix = addMovie("The Matrix", 1999, scienceFiction);
        Long reloaded = addMovie("Matrix Reloaded", 2003, scienceFiction);
        Long amelie = addMovie("Amelie", 2001, comedy);
        ratingService.setRating(userId, matrix, rating(9));
        ratingService.setRating(userId, amelie, rating(5));

        assertEquals(List.of(reloaded, matrix), ids(search("matrix", null, null, null)));
        assertEquals(List.of(matrix), ids(search(null, 1999, null, null)));
        assertEquals(List.of(amelie), ids(search(null, null, comedy, null)));
        assertEquals(List.of(matrix), ids(search(null, null, null, 8)));
        assertEquals(4, search(null, null, null, null).size());
    }

    @Test
    void onlyAnAdminCanCreateMovies() {
        MovieRequest request = movieRequest("Some movie", 2000, genreId("drama"));

        assertThrows(ForbiddenOperationException.class,
                () -> movieService.create(userId, request));
        assertEquals(1, countRows("movies"));
    }

    @Test
    void movieNeedsExistingGenresAndValidData() {
        MovieRequest unknownGenre = movieRequest("Some movie", 2000, 999999L);
        MovieRequest tooOld = movieRequest("Some movie", 1800, genreId("drama"));
        MovieRequest withoutGenres = movieRequest("Some movie", 2000, genreId("drama"));
        withoutGenres.setGenreIds(new HashSet<>());

        assertThrows(ResourceNotFoundException.class,
                () -> movieService.create(adminId, unknownGenre));
        InvalidRequestException yearError = assertThrowsExactly(
                InvalidRequestException.class,
                () -> movieService.create(adminId, tooOld)
        );

        assertTrue(
                yearError.getMessage().startsWith("releaseYear: ")
        );

        InvalidRequestException genreError = assertThrowsExactly(
                InvalidRequestException.class,
                () -> movieService.create(adminId, withoutGenres)
        );

        assertTrue(
                genreError.getMessage().startsWith("genreIds: ")
        );
        assertEquals(1, countRows("movies"));
    }

    @Test
    void shouldRejectPosterUrlWithUnsupportedProtocol() {
        MovieRequest request = movieRequest(
                "Some movie",
                2000,
                genreId("drama")
        );

        request.setPosterUrl(
                "ftp://example.com/poster.jpg"
        );

        InvalidRequestException error = assertThrowsExactly(
                InvalidRequestException.class,
                () -> movieService.create(adminId, request)
        );

        assertEquals(
                "Invalid poster URL",
                error.getMessage()
        );

        assertEquals(1, countRows("movies"));
    }

    @Test
    void shouldRejectMalformedPosterUrl() {
        MovieRequest request = movieRequest(
                "Some movie",
                2000,
                genreId("drama")
        );

        request.setPosterUrl(
                "https://example.com/invalid poster.jpg"
        );

        InvalidRequestException error = assertThrowsExactly(
                InvalidRequestException.class,
                () -> movieService.create(adminId, request)
        );

        assertEquals(
                "Invalid poster URL",
                error.getMessage()
        );

        assertEquals(1, countRows("movies"));
    }

    @Test
    void shouldRejectPosterUrlWithoutHost() {
        MovieRequest request = movieRequest(
                "Some movie",
                2000,
                genreId("drama")
        );

        request.setPosterUrl(
                "https:///poster.jpg"
        );

        InvalidRequestException error = assertThrowsExactly(
                InvalidRequestException.class,
                () -> movieService.create(adminId, request)
        );

        assertEquals(
                "Invalid poster URL",
                error.getMessage()
        );

        assertEquals(1, countRows("movies"));
    }

    @Test
    void topRatedNeedsAtLeastFiveVotes() {
        List<Long> voters = createVoters(5);
        Long popular = addMovie("Popular", 2010, genreId("drama"));
        for (int i = 0; i < 4; i++) {
            ratingService.setRating(voters.get(i), popular, rating(10));
        }
        assertTrue(movieService.getTopRated(0, 10).isEmpty());

        ratingService.setRating(voters.get(4), popular, rating(10));

        List<MovieResponse> top = movieService.getTopRated(0, 10);
        assertEquals(1, top.size());
        assertEquals(popular, top.get(0).getId());
        assertEquals(10.0, top.get(0).getAverageRating(), 0.001);
        assertEquals(5, top.get(0).getRatingCount());
    }

    @Test
    void topRatedIsOrderedByAverageThenByVotes() {
        List<Long> voters = createVoters(6);
        Long best = addMovie("Best", 2010, genreId("drama"));
        Long fewerVotes = addMovie("Fewer votes", 2011, genreId("drama"));
        Long moreVotes = addMovie("More votes", 2012, genreId("drama"));
        for (int i = 0; i < 5; i++) {
            ratingService.setRating(voters.get(i), best, rating(10));
            ratingService.setRating(voters.get(i), fewerVotes, rating(8));
        }
        for (int i = 0; i < 6; i++) {
            ratingService.setRating(voters.get(i), moreVotes, rating(8));
        }

        assertEquals(List.of(best, moreVotes, fewerVotes), ids(movieService.getTopRated(0, 10)));
    }

    @Test
    void deactivatedMovieLeavesTheCatalog() {
        List<Long> voters = createVoters(5);
        Long popular = addMovie("Popular", 2010, genreId("drama"));
        for (Long voter : voters) {
            ratingService.setRating(voter, popular, rating(9));
        }
        assertThrows(ForbiddenOperationException.class,
                () -> movieService.deactivate(userId, popular));

        movieService.deactivate(adminId, popular);

        assertThrows(ResourceNotFoundException.class, () -> movieService.getById(popular));
        assertTrue(ids(search("popular", null, null, null)).isEmpty());
        assertTrue(movieService.getTopRated(0, 10).isEmpty());
    }

    private Long addMovie(String title, int year, Long genreId) {
        return movieService.create(adminId, movieRequest(title, year, genreId)).getId();
    }

    private MovieRequest movieRequest(String title, int year, Long genreId) {
        Set<Long> genreIds = new HashSet<>();
        genreIds.add(genreId);
        MovieRequest request = new MovieRequest();
        request.setTitle(title);
        request.setReleaseYear(year);
        request.setDurationMinutes(120);
        request.setGenreIds(genreIds);
        return request;
    }

    private Long genreId(String name) {
        return genreRepository.findByNameIgnoreCase(name).orElseThrow().getId();
    }

    private List<MovieResponse> search(String title, Integer year, Long genreId, Integer minScore) {
        MovieSearchRequest request = new MovieSearchRequest();
        request.setTitle(title);
        request.setYear(year);
        request.setGenreId(genreId);
        request.setMinScore(minScore);
        return movieService.search(request);
    }

    private List<Long> ids(List<MovieResponse> movies) {
        List<Long> result = new ArrayList<>();
        for (MovieResponse movie : movies) {
            result.add(movie.getId());
        }
        return result;
    }

    private List<Long> createVoters(int count) {
        List<Long> voters = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            voters.add(createUser("voter" + i, Role.USER, true));
        }
        return voters;
    }
}
