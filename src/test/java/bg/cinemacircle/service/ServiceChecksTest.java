package bg.cinemacircle.service;

import bg.cinemacircle.dto.request.RatingRequest;
import bg.cinemacircle.exception.ForbiddenOperationException;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.MovieRepository;
import bg.cinemacircle.repository.UserRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import bg.cinemacircle.exception.InvalidRequestException;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

class ServiceChecksTest {
    private final UserRepository userRepository = mock(UserRepository.class);
    private final MovieRepository movieRepository = mock(MovieRepository.class);
    private final ServiceChecks checks = new ServiceChecks(userRepository,
            movieRepository, Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void idMustBePositive() {
        checks.id(1L);

        assertEquals(
                "Id must be positive",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.id(null)
                ).getMessage()
        );

        assertEquals(
                "Id must be positive",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.id(0L)
                ).getMessage()
        );

        assertEquals(
                "Id must be positive",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.id(-5L)
                ).getMessage()
        );
    }

    @Test
    void pageAndSizeMustBeInRange() {
        PageRequest page = checks.page(2, 10);

        assertEquals(2, page.getPageNumber());
        assertEquals(10, page.getPageSize());

        assertEquals(
                "Invalid page or size",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.page(-1, 10)
                ).getMessage()
        );

        assertEquals(
                "Invalid page or size",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.page(0, 0)
                ).getMessage()
        );

        assertEquals(
                "Invalid page or size",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.page(0, 51)
                ).getMessage()
        );
    }

    @Test
    void textIsTrimmedAndItsLengthIsChecked() {
        assertEquals("abc", checks.text("  abc  ", 3, 10));

        assertEquals(
                "Invalid text length",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.text(" ab ", 3, 10)
                ).getMessage()
        );

        assertEquals(
                "Invalid text length",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.text("abcdefghijk", 3, 10)
                ).getMessage()
        );

        assertEquals(
                "Text is required",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.text(null, 3, 10)
                ).getMessage()
        );
    }

    @Test
    void emojiIsCountedAsOneCharacter() {
        String emoji = "\uD83D\uDE00";

        assertThrowsExactly(InvalidRequestException.class,
                () -> checks.text(emoji.repeat(5), 10, 5000));
        assertEquals(emoji.repeat(10), checks.text(emoji.repeat(10), 10, 5000));
    }

    @Test
    void blankOptionalTextBecomesNull() {
        assertNull(checks.optionalText(null));
        assertNull(checks.optionalText("   "));
        assertEquals("poster", checks.optionalText("  poster "));
    }

    @Test
    void requestIsValidatedWithItsAnnotations() {
        RatingRequest request = new RatingRequest();

        request.setScore(5);
        checks.validate(request);

        request.setScore(11);

        InvalidRequestException error = assertThrowsExactly(
                InvalidRequestException.class,
                () -> checks.validate(request)
        );

        assertTrue(error.getMessage().startsWith("score: "));

        assertEquals(
                "Request is required",
                assertThrowsExactly(
                        InvalidRequestException.class,
                        () -> checks.validate(null)
                ).getMessage()
        );
    }

    @Test
    void unknownUserIsNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> checks.user(1L));
    }

    @Test
    void disabledUserIsForbidden() {
        AppUser user = new AppUser();
        user.setEnabled(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        assertThrows(ForbiddenOperationException.class, () -> checks.user(1L));
    }

    @Test
    void onlyAdminPassesTheAdminCheck() {
        AppUser regular = new AppUser();
        regular.setRole(Role.USER);
        AppUser admin = new AppUser();
        admin.setRole(Role.ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(regular));
        when(userRepository.findById(2L)).thenReturn(Optional.of(admin));
        assertThrows(ForbiddenOperationException.class, () -> checks.admin(1L));
        assertSame(admin, checks.admin(2L));
    }

    @Test
    void movieLookupsUseTheRightQueries() {
        Movie movie = new Movie();
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(movieRepository.findByIdAndActiveTrue(2L)).thenReturn(Optional.empty());
        when(movieRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(movie));
        when(movieRepository.findAnyByIdForUpdate(4L)).thenReturn(Optional.of(movie));

        assertSame(movie, checks.movie(1L));
        assertThrows(ResourceNotFoundException.class, () -> checks.activeMovie(2L));
        assertSame(movie, checks.lockActiveMovie(3L));
        assertSame(movie, checks.lockMovie(4L));
        verify(movieRepository).findByIdForUpdate(3L);
        verify(movieRepository).findAnyByIdForUpdate(4L);
    }
}
