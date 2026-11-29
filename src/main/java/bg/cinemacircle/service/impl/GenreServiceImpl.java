package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.GenreRequest;
import bg.cinemacircle.dto.response.GenreResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.mapper.GenreMapper;
import bg.cinemacircle.model.Genre;
import bg.cinemacircle.repository.GenreRepository;
import bg.cinemacircle.repository.MovieRepository;
import bg.cinemacircle.service.GenreService;
import bg.cinemacircle.service.ServiceChecks;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class GenreServiceImpl implements GenreService {
    private final GenreRepository genreRepository;
    private final MovieRepository movieRepository;
    private final GenreMapper genreMapper;
    private final ServiceChecks checks;

    public GenreServiceImpl(GenreRepository genreRepository,
                            MovieRepository movieRepository,
                            GenreMapper genreMapper,
                            ServiceChecks checks) {
        this.genreRepository = genreRepository;
        this.movieRepository = movieRepository;
        this.genreMapper = genreMapper;
        this.checks = checks;
    }

    @Override
    public List<GenreResponse> getAll() {
        List<GenreResponse> result = new ArrayList<>();
        for (Genre genre : genreRepository.findAll(Sort.by("name"))) {
            result.add(genreMapper.toResponse(genre));
        }
        return result;
    }

    @Override
    @Transactional
    public GenreResponse create(Long currentUserId, GenreRequest request) {
        checks.admin(currentUserId);
        checks.validate(request);
        String name = checks.text(request.getName(), 1, 50)
                .toLowerCase(Locale.ROOT);
        if (genreRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Genre already exists");
        }
        Genre genre = new Genre();
        genre.setName(name);
        saveGenre(genre);
        return genreMapper.toResponse(genre);
    }

    @Override
    @Transactional
    public GenreResponse update(Long currentUserId, Long genreId,
                                GenreRequest request) {
        checks.admin(currentUserId);
        checks.id(genreId);
        checks.validate(request);
        Genre genre = genreRepository.findById(genreId)
                .orElseThrow(() -> new ResourceNotFoundException("Genre not found"));
        String name = checks.text(request.getName(), 1, 50)
                .toLowerCase(Locale.ROOT);
        Optional<Genre> existing = genreRepository.findByNameIgnoreCase(name);
        if (existing.isPresent() && !existing.get().getId().equals(genreId)) {
            throw new ConflictException("Genre already exists");
        }
        genre.setName(name);
        saveGenre(genre);
        return genreMapper.toResponse(genre);
    }

    @Override
    @Transactional
    public void delete(Long currentUserId, Long genreId) {
        checks.admin(currentUserId);
        checks.id(genreId);
        Genre genre = genreRepository.findById(genreId)
                .orElseThrow(() -> new ResourceNotFoundException("Genre not found"));
        if (movieRepository.existsByGenres_Id(genreId)) {
            throw new ConflictException("Genre is used by a movie");
        }
        try {
            genreRepository.delete(genre);
            genreRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Genre is used by a movie");
        }
    }

    private void saveGenre(Genre genre) {
        try {
            genreRepository.saveAndFlush(genre);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Genre name conflicts with existing data");
        }
    }
}
