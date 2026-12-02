package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.response.WatchlistItemResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.mapper.WatchlistItemMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.WatchlistItem;
import bg.cinemacircle.repository.WatchedMovieRepository;
import bg.cinemacircle.repository.WatchlistItemRepository;
import bg.cinemacircle.service.ServiceChecks;
import bg.cinemacircle.service.WatchlistService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class WatchlistServiceImpl implements WatchlistService {
    private final WatchlistItemRepository watchlistRepository;
    private final WatchedMovieRepository watchedRepository;
    private final WatchlistItemMapper watchlistMapper;
    private final ServiceChecks checks;

    public WatchlistServiceImpl(WatchlistItemRepository watchlistRepository,
                                WatchedMovieRepository watchedRepository,
                                WatchlistItemMapper watchlistMapper,
                                ServiceChecks checks) {
        this.watchlistRepository = watchlistRepository;
        this.watchedRepository = watchedRepository;
        this.watchlistMapper = watchlistMapper;
        this.checks = checks;
    }

    @Override
    public List<WatchlistItemResponse> getMyWatchlist(Long currentUserId,
                                                      int page, int size) {
        checks.user(currentUserId);
        List<WatchlistItem> items = watchlistRepository
                .findByUser_IdOrderByAddedAtDescIdDesc(
                        currentUserId, checks.page(page, size));
        List<WatchlistItemResponse> result = new ArrayList<>();
        for (WatchlistItem item : items) {
            result.add(watchlistMapper.toResponse(item));
        }
        return result;
    }

    @Override
    @Transactional
    public WatchlistItemResponse add(Long currentUserId, Long movieId) {
        AppUser user = checks.user(currentUserId);
        Movie movie = checks.lockActiveMovie(movieId);
        if (watchedRepository.existsByUser_IdAndMovie_Id(
                currentUserId, movieId)) {
            throw new ConflictException("Movie is already watched");
        }
        Optional<WatchlistItem> existing = watchlistRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        if (existing.isPresent()) {
            return watchlistMapper.toResponse(existing.get());
        }
        WatchlistItem item = new WatchlistItem();
        item.setUser(user);
        item.setMovie(movie);
        item.setAddedAt(Instant.now());
        return watchlistMapper.toResponse(
                watchlistRepository.saveAndFlush(item));
    }

    @Override
    @Transactional
    public void remove(Long currentUserId, Long movieId) {
        checks.user(currentUserId);
        checks.lockMovie(movieId);
        Optional<WatchlistItem> item = watchlistRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        if (item.isPresent()) {
            watchlistRepository.delete(item.get());
            watchlistRepository.flush();
        }
    }
}
