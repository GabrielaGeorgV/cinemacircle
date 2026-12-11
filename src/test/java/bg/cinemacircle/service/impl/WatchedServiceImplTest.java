package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.WatchedRequest;
import bg.cinemacircle.dto.response.WatchedMovieResponse;
import bg.cinemacircle.mapper.WatchedMovieMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.WatchedMovie;
import bg.cinemacircle.model.WatchlistItem;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.WatchedMovieRepository;
import bg.cinemacircle.repository.WatchlistItemRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WatchedServiceImplTest extends ServiceUnitTestBase {
    private final WatchedMovieRepository watchedRepository =
            mock(WatchedMovieRepository.class);
    private final WatchlistItemRepository watchlistRepository =
            mock(WatchlistItemRepository.class);
    private final WatchedServiceImpl service = new WatchedServiceImpl(
            watchedRepository, watchlistRepository, new WatchedMovieMapper(), checks);

    @Test
    void markingCreatesTheRecordAndRemovesTheWatchlistItem() {
        AppUser user = givenUser(1L, Role.USER);
        Movie movie = givenMovie(5L);
        WatchlistItem listed = new WatchlistItem();
        listed.setUser(user);
        listed.setMovie(movie);
        when(watchedRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());
        when(watchedRepository.saveAndFlush(any(WatchedMovie.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(watchlistRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.of(listed));

        WatchedMovieResponse response = service.markAsWatched(1L, 5L, new WatchedRequest());

        assertEquals(5L, response.getMovieId());
        assertNotNull(response.getWatchedAt());
        assertFalse(response.getWatchedAt().isAfter(Instant.now()));
        verify(watchlistRepository).delete(listed);
    }

    @Test
    void givenDateIsStored() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        Instant date = Instant.parse("2025-03-01T10:15:30Z");
        WatchedRequest request = new WatchedRequest();
        request.setWatchedAt(date);
        when(watchedRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());
        when(watchedRepository.saveAndFlush(any(WatchedMovie.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(watchlistRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());

        WatchedMovieResponse response = service.markAsWatched(1L, 5L, request);

        assertEquals(date, response.getWatchedAt());
        verify(watchlistRepository, never()).delete(any(WatchlistItem.class));
    }

    @Test
    void markingAgainKeepsTheFirstDate() {
        AppUser user = givenUser(1L, Role.USER);
        Movie movie = givenMovie(5L);
        Instant first = Instant.parse("2025-03-01T10:15:30Z");
        WatchedMovie existing = new WatchedMovie();
        existing.setId(4L);
        existing.setUser(user);
        existing.setMovie(movie);
        existing.setWatchedAt(first);
        WatchedRequest request = new WatchedRequest();
        request.setWatchedAt(Instant.parse("2026-01-01T00:00:00Z"));
        when(watchedRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.of(existing));
        when(watchlistRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());

        WatchedMovieResponse response = service.markAsWatched(1L, 5L, request);

        assertEquals(4L, response.getId());
        assertEquals(first, response.getWatchedAt());
        verify(watchedRepository, never()).saveAndFlush(any(WatchedMovie.class));
    }

    @Test
    void futureDateIsRefusedBeforeAnythingIsSaved() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        WatchedRequest request = new WatchedRequest();
        request.setWatchedAt(Instant.now().plusSeconds(3600));

        assertThrows(IllegalArgumentException.class,
                () -> service.markAsWatched(1L, 5L, request));
        verifyNoInteractions(watchedRepository, watchlistRepository);
    }
}
