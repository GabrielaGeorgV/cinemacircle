package bg.cinemacircle.integration;

import bg.cinemacircle.dto.request.GenreRequest;
import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.response.GenreResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.exception.ForbiddenOperationException;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GenreServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void defaultGenresAreCreatedByTheMigration() {
        assertEquals(12, genreService.getAll().size());
    }

    @Test
    void adminCreatesAGenreInLowerCase() {
        GenreResponse response = genreService.create(adminId, genre("Test-Noir"));

        assertEquals("test-noir", response.getName());
        assertEquals(13, genreService.getAll().size());
    }

    @Test
    void duplicateGenreNameIsRefusedInAnyCase() {
        genreService.create(adminId, genre("test-noir"));

        assertThrows(ConflictException.class,
                () -> genreService.create(adminId, genre("TEST-NOIR")));
        assertEquals(13, genreService.getAll().size());
    }

    @Test
    void onlyAnAdminManagesGenres() {
        Long id = genreService.create(adminId, genre("test-noir")).getId();

        assertThrows(ForbiddenOperationException.class,
                () -> genreService.create(userId, genre("test-western")));
        assertThrows(ForbiddenOperationException.class,
                () -> genreService.update(userId, id, genre("test-western")));
        assertThrows(ForbiddenOperationException.class,
                () -> genreService.delete(userId, id));
    }

    @Test
    void renamingToAnExistingNameIsRefused() {
        Long id = genreService.create(adminId, genre("test-noir")).getId();

        assertThrows(ConflictException.class,
                () -> genreService.update(adminId, id, genre("drama")));
        assertEquals("test-western",
                genreService.update(adminId, id, genre("Test-Western")).getName());
    }

    @Test
    void genreUsedByAMovieCannotBeDeleted() {
        Long used = genreService.create(adminId, genre("test-used")).getId();
        Long unused = genreService.create(adminId, genre("test-unused")).getId();
        Set<Long> genreIds = new HashSet<>();
        genreIds.add(used);
        MovieRequest movie = new MovieRequest();
        movie.setTitle("Some movie");
        movie.setReleaseYear(2000);
        movie.setDurationMinutes(100);
        movie.setGenreIds(genreIds);
        movieService.create(adminId, movie);

        assertThrows(ConflictException.class, () -> genreService.delete(adminId, used));
        genreService.delete(adminId, unused);

        assertEquals(13, genreService.getAll().size());
    }

    @Test
    void twoGenresWithTheSameNameAtTheSameTimeLeaveOne() throws Exception {
        for (int round = 0; round < 30; round++) {
            String name = "test-race-" + round;

            Throwable[] errors = runTogether(
                    () -> genreService.create(adminId, genre(name)),
                    () -> genreService.create(adminId, genre(name)));

            assertEquals(1, countFailures(errors, ConflictException.class));
            assertEquals(1, jdbc.queryForObject(
                    "select count(*) from genres where name = ?", Integer.class, name));
        }
    }

    private GenreRequest genre(String name) {
        GenreRequest request = new GenreRequest();
        request.setName(name);
        return request;
    }
}
