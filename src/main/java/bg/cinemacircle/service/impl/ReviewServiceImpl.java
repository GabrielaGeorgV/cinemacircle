package bg.cinemacircle.service.impl;

import bg.cinemacircle.dto.request.ReviewRequest;
import bg.cinemacircle.dto.response.ReviewResponse;
import bg.cinemacircle.exception.ConflictException;
import bg.cinemacircle.exception.ForbiddenOperationException;
import bg.cinemacircle.exception.ResourceNotFoundException;
import bg.cinemacircle.mapper.ReviewMapper;
import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.model.Movie;
import bg.cinemacircle.model.Review;
import bg.cinemacircle.model.enums.Role;
import bg.cinemacircle.repository.ReviewRepository;
import bg.cinemacircle.service.ReviewService;
import bg.cinemacircle.service.ServiceChecks;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ReviewServiceImpl implements ReviewService {
    private final ReviewRepository reviewRepository;
    private final ReviewMapper reviewMapper;
    private final ServiceChecks checks;

    public ReviewServiceImpl(ReviewRepository reviewRepository,
                             ReviewMapper reviewMapper,
                             ServiceChecks checks) {
        this.reviewRepository = reviewRepository;
        this.reviewMapper = reviewMapper;
        this.checks = checks;
    }

    @Override
    public List<ReviewResponse> getMovieReviews(Long movieId,
                                                int page, int size) {
        checks.activeMovie(movieId);
        return mapReviews(reviewRepository
                .findByMovie_IdOrderByCreatedAtDescIdDesc(
                        movieId, checks.page(page, size)));
    }

    @Override
    public List<ReviewResponse> getMyReviews(Long currentUserId,
                                             int page, int size) {
        checks.user(currentUserId);
        return mapReviews(reviewRepository
                .findByUser_IdOrderByCreatedAtDescIdDesc(
                        currentUserId, checks.page(page, size)));
    }

    @Override
    @Transactional
    public ReviewResponse create(Long currentUserId, Long movieId,
                                 ReviewRequest request) {
        AppUser user = checks.user(currentUserId);
        checks.validate(request);
        Movie movie = checks.lockActiveMovie(movieId);
        if (reviewRepository.findByUser_IdAndMovie_Id(
                currentUserId, movieId).isPresent()) {
            throw new ConflictException("Review already exists");
        }
        Review review = new Review();
        review.setUser(user);
        review.setMovie(movie);
        review.setContent(checks.text(request.getContent(), 10, 5000));
        review.setCreatedAt(Instant.now());
        return reviewMapper.toResponse(reviewRepository.saveAndFlush(review));
    }

    @Override
    @Transactional
    public ReviewResponse update(Long currentUserId, Long reviewId,
                                 ReviewRequest request) {
        checks.user(currentUserId);
        checks.id(reviewId);
        checks.validate(request);
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        if (!review.getUser().getId().equals(currentUserId)) {
            throw new ForbiddenOperationException("Only the author can edit");
        }
        review.setContent(checks.text(request.getContent(), 10, 5000));
        return reviewMapper.toResponse(reviewRepository.saveAndFlush(review));
    }

    @Override
    @Transactional
    public void delete(Long currentUserId, Long reviewId) {
        AppUser user = checks.user(currentUserId);
        checks.id(reviewId);
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        boolean isAuthor = review.getUser().getId().equals(currentUserId);
        if (!isAuthor && user.getRole() != Role.ADMIN) {
            throw new ForbiddenOperationException("Cannot delete this review");
        }
        reviewRepository.delete(review);
        reviewRepository.flush();
    }

    private List<ReviewResponse> mapReviews(List<Review> reviews) {
        List<ReviewResponse> result = new ArrayList<>();
        for (Review review : reviews) {
            result.add(reviewMapper.toResponse(review));
        }
        return result;
    }
}
