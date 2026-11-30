package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.RatingRequest;
import bg.cinemacircle.dto.response.RatingResponse;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.mapper.RatingMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.Rating;
import bg.cinemacircle.repository.RatingRepository;
import bg.cinemacircle.service.RatingService;
import bg.cinemacircle.service.ServiceChecks;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class RatingServiceImpl implements RatingService {
    private final RatingRepository ratingRepository;
    private final RatingMapper ratingMapper;
    private final ServiceChecks checks;

    public RatingServiceImpl(RatingRepository ratingRepository,
                             RatingMapper ratingMapper,
                             ServiceChecks checks) {
        this.ratingRepository = ratingRepository;
        this.ratingMapper = ratingMapper;
        this.checks = checks;
    }

    @Override
    @Transactional
    public RatingResponse setRating(Long currentUserId, Long movieId,
                                    RatingRequest request) {
        AppUser user = checks.user(currentUserId);
        checks.validate(request);
        Movie movie = checks.lockActiveMovie(movieId);
        Optional<Rating> existing = ratingRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        Rating rating;
        if (existing.isPresent()) {
            rating = existing.get();
        } else {
            rating = new Rating();
            rating.setUser(user);
            rating.setMovie(movie);
        }
        rating.setScore(request.getScore());
        return ratingMapper.toResponse(ratingRepository.saveAndFlush(rating));
    }

    @Override
    public RatingResponse getMyRating(Long currentUserId, Long movieId) {
        checks.user(currentUserId);
        checks.movie(movieId);
        Rating rating = ratingRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId)
                .orElseThrow(() -> new ResourceNotFoundException("Rating not found"));
        return ratingMapper.toResponse(rating);
    }

    @Override
    @Transactional
    public void deleteMyRating(Long currentUserId, Long movieId) {
        checks.user(currentUserId);
        checks.lockMovie(movieId);
        Optional<Rating> rating = ratingRepository
                .findByUser_IdAndMovie_Id(currentUserId, movieId);
        if (rating.isPresent()) {
            ratingRepository.delete(rating.get());
            ratingRepository.flush();
        }
    }

    @Override
    public List<RatingResponse> getMovieRatings(Long movieId,
                                                int page, int size) {
        checks.activeMovie(movieId);
        List<Rating> ratings = ratingRepository
                .findByMovie_IdOrderByIdDesc(movieId, checks.page(page, size));
        List<RatingResponse> result = new ArrayList<>();
        for (Rating rating : ratings) {
            result.add(ratingMapper.toResponse(rating));
        }
        return result;
    }
}
