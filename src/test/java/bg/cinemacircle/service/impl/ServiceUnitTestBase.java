package bg.cinemacircle.service.impl;

import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.MovieRepository;
import bg.cinemacircle.repository.UserRepository;
import bg.cinemacircle.service.ServiceChecks;
import jakarta.validation.Validation;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

abstract class ServiceUnitTestBase {
    final UserRepository userRepository = mock(UserRepository.class);
    final MovieRepository movieRepository = mock(MovieRepository.class);
    final ServiceChecks checks = new ServiceChecks(userRepository, movieRepository,
            Validation.buildDefaultValidatorFactory().getValidator());

    AppUser givenUser(Long id, Role role) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setUsername("user" + id);
        user.setRole(role);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    Movie givenMovie(Long id) {
        Movie movie = new Movie();
        movie.setId(id);
        movie.setTitle("Movie " + id);
        when(movieRepository.findByIdForUpdate(id)).thenReturn(Optional.of(movie));
        when(movieRepository.findAnyByIdForUpdate(id)).thenReturn(Optional.of(movie));
        return movie;
    }
}
