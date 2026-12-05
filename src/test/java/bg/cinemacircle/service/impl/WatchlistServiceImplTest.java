package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.response.WatchlistItemResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.mapper.WatchlistItemMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.WatchlistItem;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.WatchedMovieRepository;
import bg.cinemacircle.repository.WatchlistItemRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WatchlistServiceImplTest extends ServiceUnitTestBase {
    private final WatchlistItemRepository watchlistRepository =
            mock(WatchlistItemRepository.class);
    private final WatchedMovieRepository watchedRepository =
            mock(WatchedMovieRepository.class);
    private final WatchlistServiceImpl service = new WatchlistServiceImpl(
            watchlistRepository, watchedRepository, new WatchlistItemMapper(), checks);

    @Test
    void newMovieIsAddedWithDate() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        when(watchedRepository.existsByUser_IdAndMovie_Id(1L, 5L)).thenReturn(false);
        when(watchlistRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());
        when(watchlistRepository.saveAndFlush(any(WatchlistItem.class)))
                .thenAnswer(call -> call.getArgument(0));

        WatchlistItemResponse response = service.add(1L, 5L);

        assertEquals(5L, response.getMovieId());
        assertEquals("Movie 5", response.getMovieTitle());
        assertNotNull(response.getAddedAt());
    }

    @Test
    void movieAlreadyInTheListIsReturnedWithTheOldDate() {
        AppUser user = givenUser(1L, Role.USER);
        Movie movie = givenMovie(5L);
        WatchlistItem existing = new WatchlistItem();
        existing.setId(3L);
        existing.setUser(user);
        existing.setMovie(movie);
        existing.setAddedAt(Instant.parse("2026-01-01T10:00:00Z"));
        when(watchedRepository.existsByUser_IdAndMovie_Id(1L, 5L)).thenReturn(false);
        when(watchlistRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.of(existing));

        WatchlistItemResponse response = service.add(1L, 5L);

        assertEquals(3L, response.getId());
        assertEquals(Instant.parse("2026-01-01T10:00:00Z"), response.getAddedAt());
        verify(watchlistRepository, never()).saveAndFlush(any(WatchlistItem.class));
    }

    @Test
    void watchedMovieCannotBeAdded() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        when(watchedRepository.existsByUser_IdAndMovie_Id(1L, 5L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.add(1L, 5L));
        verify(watchlistRepository, never()).saveAndFlush(any(WatchlistItem.class));
    }

    @Test
    void removingMissingItemDoesNothing() {
        givenUser(1L, Role.USER);
        givenMovie(5L);
        when(watchlistRepository.findByUser_IdAndMovie_Id(1L, 5L))
                .thenReturn(Optional.empty());

        service.remove(1L, 5L);

        verify(watchlistRepository, never()).delete(any(WatchlistItem.class));
    }
}
