package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.dto.response.WatchedMovieResponse;
import bg.cinemacircle.mapper.WatchedMovieMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.WatchedMovie;
import bg.cinemacircle.model.WatchlistItem;
import bg.cinemacircle.repository.WatchedMovieRepository;
import bg.cinemacircle.repository.WatchlistItemRepository;
import bg.cinemacircle.service.ServiceChecks;
import bg.cinemacircle.service.WatchedService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class WatchedServiceImpl implements WatchedService {
    private final WatchedMovieRepository watchedRepository;
    private final WatchlistItemRepository watchlistRepository;
    private final WatchedMovieMapper watchedMapper;
    private final ServiceChecks checks;

    public WatchedServiceImpl(WatchedMovieRepository watchedRepository,
                              WatchlistItemRepository watchlistRepository,
                              WatchedMovieMapper watchedMapper,
                              ServiceChecks checks) {
        this.watchedRepository = watchedRepository;
        this.watchlistRepository = watchlistRepository;
        this.watchedMapper = watchedMapper;
        this.checks = checks;
    }

    @Override
    public List<WatchedMovieResponse> getMyHistory(Long currentUserId,
                                                   int page, int size) {
        checks.user(currentUserId);
        List<WatchedMovie> items = watchedRepository
                .findByUser_IdOrderByWatchedAtDescIdDesc(
                        currentUserId, checks.page(page, size));
        List<WatchedMovieResponse> result = new ArrayList<>();
        for (WatchedMovie item : items) {
            result.add(watchedMapper.toResponse(item));
        }
        return result;
    }

    @Override
    @Transactional
    public WatchedMovieResponse markAsWatched(Long currentUserId,
                                              Long movieId, WatchedRequest request) {
        AppUser user = checks.user(currentUserId);
        checks.validate(request);
        Movie movie = checks.lockActiveMovie(movieId);
        Optional<WatchedMovie> existing = watchedRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        WatchedMovie item;
        if (existing.isPresent()) {
            item = existing.get();
        } else {
            item = new WatchedMovie();
            item.setUser(user);
            item.setMovie(movie);
            Instant date = request.getWatchedAt();
            if (date == null) {
                date = Instant.now();
            }
            item.setWatchedAt(date);
            watchedRepository.saveAndFlush(item);
        }
        Optional<WatchlistItem> watchlistItem = watchlistRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        if (watchlistItem.isPresent()) {
            watchlistRepository.delete(watchlistItem.get());
            watchlistRepository.flush();
        }
        return watchedMapper.toResponse(item);
    }

    @Override
    @Transactional
    public void remove(Long currentUserId, Long movieId) {
        checks.user(currentUserId);
        checks.lockMovie(movieId);
        Optional<WatchedMovie> item = watchedRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        if (item.isPresent()) {
            watchedRepository.delete(item.get());
            watchedRepository.flush();
        }
    }
}
