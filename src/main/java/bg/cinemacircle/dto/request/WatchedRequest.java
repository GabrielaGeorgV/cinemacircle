package bg.cinemacircle.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.PastOrPresent;

import java.time.Instant;

public class WatchedRequest {
    @Schema(example = "2026-01-15T19:30:00Z")
    @PastOrPresent
    private Instant watchedAt;
    public WatchedRequest() {
    }
    public Instant getWatchedAt() {
        return watchedAt;
    }
    public void setWatchedAt(Instant watchedAt) {
        this.watchedAt = watchedAt;
    }

}
