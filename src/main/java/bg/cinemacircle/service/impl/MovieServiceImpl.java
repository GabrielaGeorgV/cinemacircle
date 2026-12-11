package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.MovieRequest;
import bg.cinemacircle.dto.request.MovieSearchRequest;
import bg.cinemacircle.dto.response.MovieResponse;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.mapper.MovieMapper;
import bg.cinemacircle.model.Genre;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.repository.GenreRepository;
import bg.cinemacircle.repository.MovieRepository;
import bg.cinemacircle.repository.RatingRepository;
import bg.cinemacircle.service.MovieService;
import bg.cinemacircle.service.ServiceChecks;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import bg.cinemacircle.exception.InvalidRequestException;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class MovieServiceImpl implements MovieService {
    private final MovieRepository movieRepository;
    private final GenreRepository genreRepository;
    private final RatingRepository ratingRepository;
    private final MovieMapper movieMapper;
    private final ServiceChecks checks;

    public MovieServiceImpl(MovieRepository movieRepository,
                            GenreRepository genreRepository,
                            RatingRepository ratingRepository,
                            MovieMapper movieMapper,
                            ServiceChecks checks) {
        this.movieRepository = movieRepository;
        this.genreRepository = genreRepository;
        this.ratingRepository = ratingRepository;
        this.movieMapper = movieMapper;
        this.checks = checks;
    }

    @Override
    public List<MovieResponse> search(MovieSearchRequest request) {
        checks.validate(request);
        String title = checks.optionalText(request.getTitle());
        if (title == null) {
            title = "";
        }
        Double minScore = null;
        if (request.getMinScore() != null) {
            minScore = request.getMinScore().doubleValue();
        }
        List<Movie> movies = movieRepository.search(
                "%" + title + "%", request.getYear(), request.getGenreId(),
                minScore, checks.page(request.getPage(), request.getSize()));
        return mapMovies(movies);
    }

    @Override
    public MovieResponse getById(Long movieId) {
        return mapMovie(checks.activeMovie(movieId));
    }

    @Override
    public List<MovieResponse> getTopRated(int page, int size) {
        List<Movie> movies = ratingRepository.findTopRated(
                5L, checks.page(page, size));
        return mapMovies(movies);
    }

    @Override
    @Transactional
    public MovieResponse create(Long currentUserId, MovieRequest request) {
        checks.admin(currentUserId);
        checks.validate(request);
        Movie movie = new Movie();
        copyFields(request, movie);
        movieRepository.saveAndFlush(movie);
        return mapMovie(movie);
    }

    @Override
    @Transactional
    public MovieResponse update(Long currentUserId, Long movieId,
                                MovieRequest request) {
        checks.admin(currentUserId);
        checks.validate(request);
        Movie movie = checks.lockActiveMovie(movieId);
        copyFields(request, movie);
        movieRepository.saveAndFlush(movie);
        return mapMovie(movie);
    }

    @Override
    @Transactional
    public void deactivate(Long currentUserId, Long movieId) {
        checks.admin(currentUserId);
        Movie movie = checks.lockActiveMovie(movieId);
        movie.setActive(false);
        movieRepository.saveAndFlush(movie);
    }

    private void copyFields(MovieRequest request, Movie movie) {

        List<Genre> genres =
                genreRepository.findAllById(request.getGenreIds());

        if (genres.size() != request.getGenreIds().size()) {
            throw new ResourceNotFoundException(
                    "One or more genres not found"
            );
        }

        String posterUrl =
                checks.optionalText(request.getPosterUrl());

        if (posterUrl != null) {

            URI uri;

            try {
                uri = URI.create(posterUrl);
            } catch (IllegalArgumentException exception) {
                throw new InvalidRequestException(
                        "Invalid poster URL"
                );
            }

            String scheme = uri.getScheme();

            if (scheme == null || uri.getHost() == null
                    || (!scheme.equalsIgnoreCase("http")
                    && !scheme.equalsIgnoreCase("https"))) {

                throw new InvalidRequestException(
                        "Invalid poster URL"
                );
            }
        }

        movie.setTitle(
                checks.text(request.getTitle(), 1, 200)
        );

        movie.setDescription(
                checks.optionalText(request.getDescription())
        );

        movie.setReleaseYear(request.getReleaseYear());
        movie.setDurationMinutes(request.getDurationMinutes());
        movie.setPosterUrl(posterUrl);
        movie.setGenres(new HashSet<>(genres));
    }

    private MovieResponse mapMovie(Movie movie) {
        Double average = ratingRepository.findAverageScore(movie.getId());
        long count = ratingRepository.countByMovie_Id(movie.getId());
        return movieMapper.toResponse(movie, average, count);
    }

    private List<MovieResponse> mapMovies(List<Movie> movies) {
        List<MovieResponse> result = new ArrayList<>();
        for (Movie movie : movies) {
            result.add(mapMovie(movie));
        }
        return result;
    }
}
