package bg.cinemacircle.integration;

import bg.cinemacircle.dto.request.RatingRequest;
import bg.cinemacircle.dto.request.ReviewRequest;
import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.GenreRepository;
import bg.cinemacircle.repository.MovieRepository;
import bg.cinemacircle.repository.UserRepository;
import bg.cinemacircle.service.FavoriteService;
import bg.cinemacircle.service.GenreService;
import bg.cinemacircle.service.MovieService;
import bg.cinemacircle.service.RatingService;
import bg.cinemacircle.service.ReviewService;
import bg.cinemacircle.service.UserService;
import bg.cinemacircle.service.WatchedService;
import bg.cinemacircle.service.WatchlistService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@SpringBootTest
@ContextConfiguration(initializers = TestDatabaseInitializer.class)
abstract class IntegrationTestBase {
    private static final String[] TABLES = {
            "watchlist_items", "watched_movies", "favorite_movies",
            "reviews", "ratings", "movie_genres", "movies", "app_users"};

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository userRepository;
    @Autowired MovieRepository movieRepository;
    @Autowired GenreRepository genreRepository;
    @Autowired UserService userService;
    @Autowired GenreService genreService;
    @Autowired MovieService movieService;
    @Autowired RatingService ratingService;
    @Autowired ReviewService reviewService;
    @Autowired FavoriteService favoriteService;
    @Autowired WatchlistService watchlistService;
    @Autowired WatchedService watchedService;

    Long adminId;
    Long userId;
    Long otherUserId;
    Long movieId;

    @BeforeEach
    void prepareDatabase() {
        String database = jdbc.queryForObject("select current_database()", String.class);
        if (!database.endsWith("_test")) {
            throw new IllegalStateException(
                    "Tests must use a database ending with _test, not " + database);
        }
        for (String table : TABLES) {
            jdbc.execute("delete from " + table);
        }
        jdbc.execute("delete from genres where name like 'test-%'");
        adminId = createUser("admin", Role.ADMIN, true);
        userId = createUser("first", Role.USER, true);
        otherUserId = createUser("second", Role.USER, true);
        movieId = createMovie("Test movie");
    }

    Long createUser(String username, Role role, boolean enabled) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        user.setPasswordHash("test-hash");
        user.setRole(role);
        user.setEnabled(enabled);
        return userRepository.save(user).getId();
    }

    Long createMovie(String title) {
        Movie movie = new Movie();
        movie.setTitle(title);
        movie.setReleaseYear(2000);
        movie.setDurationMinutes(100);
        return movieRepository.save(movie).getId();
    }

    int countRows(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    int countRowsForMovie(String table, Long movie) {
        return jdbc.queryForObject(
                "select count(*) from " + table + " where movie_id = ?",
                Integer.class, movie);
    }

    RatingRequest rating(int score) {
        RatingRequest request = new RatingRequest();
        request.setScore(score);
        return request;
    }

    ReviewRequest review(String content) {
        ReviewRequest request = new ReviewRequest();
        request.setContent(content);
        return request;
    }

    WatchedRequest watchedOn(Instant date) {
        WatchedRequest request = new WatchedRequest();
        request.setWatchedAt(date);
        return request;
    }

    // Starts both calls at the same moment and returns the error of each
    // one (null when the call succeeded).
    Throwable[] runTogether(Callable<?> first, Callable<?> second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            Future<?> firstResult = pool.submit(() -> {
                start.await();
                return first.call();
            });
            Future<?> secondResult = pool.submit(() -> {
                start.await();
                return second.call();
            });
            start.countDown();
            return new Throwable[]{errorOf(firstResult), errorOf(secondResult)};
        } finally {
            pool.shutdownNow();
        }
    }

    // Counts the failed calls and checks that each one failed with the expected error.
    int countFailures(Throwable[] errors, Class<? extends Throwable> expected) {
        int failures = 0;
        for (Throwable error : errors) {
            if (error != null) {
                assertInstanceOf(expected, error);
                failures++;
            }
        }
        return failures;
    }

    private Throwable errorOf(Future<?> result) throws Exception {
        try {
            result.get(30, TimeUnit.SECONDS);
            return null;
        } catch (ExecutionException ex) {
            return ex.getCause();
        }
    }
}
