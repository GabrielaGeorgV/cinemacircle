package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.response.FavoriteMovieResponse;
import bg.cinemacircle.mapper.FavoriteMovieMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.FavoriteMovie;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.repository.FavoriteMovieRepository;
import bg.cinemacircle.service.FavoriteService;
import bg.cinemacircle.service.ServiceChecks;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class FavoriteServiceImpl implements FavoriteService {
    private final FavoriteMovieRepository favoriteRepository;
    private final FavoriteMovieMapper favoriteMapper;
    private final ServiceChecks checks;

    public FavoriteServiceImpl(FavoriteMovieRepository favoriteRepository,
                               FavoriteMovieMapper favoriteMapper,
                               ServiceChecks checks) {
        this.favoriteRepository = favoriteRepository;
        this.favoriteMapper = favoriteMapper;
        this.checks = checks;
    }

    @Override
    public List<FavoriteMovieResponse> getMyFavorites(Long currentUserId,
                                                      int page, int size) {
        checks.user(currentUserId);
        List<FavoriteMovie> items = favoriteRepository
                .findByUser_IdOrderByAddedAtDescIdDesc(
                        currentUserId, checks.page(page, size));
        List<FavoriteMovieResponse> result = new ArrayList<>();
        for (FavoriteMovie item : items) {
            result.add(favoriteMapper.toResponse(item));
        }
        return result;
    }

    @Override
    @Transactional
    public FavoriteMovieResponse add(Long currentUserId, Long movieId) {
        AppUser user = checks.user(currentUserId);
        Movie movie = checks.lockActiveMovie(movieId);
        Optional<FavoriteMovie> existing = favoriteRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        if (existing.isPresent()) {
            return favoriteMapper.toResponse(existing.get());
        }
        FavoriteMovie item = new FavoriteMovie();
        item.setUser(user);
        item.setMovie(movie);
        item.setAddedAt(Instant.now());
        return favoriteMapper.toResponse(favoriteRepository.saveAndFlush(item));
    }

    @Override
    @Transactional
    public void remove(Long currentUserId, Long movieId) {
        checks.user(currentUserId);
        checks.lockMovie(movieId);
        Optional<FavoriteMovie> item = favoriteRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        if (item.isPresent()) {
            favoriteRepository.delete(item.get());
            favoriteRepository.flush();
        }
    }
}
