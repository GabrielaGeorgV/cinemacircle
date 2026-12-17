package bg.cinemacircle.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class RatingRequest {
    @Schema(example = "9")
    @NotNull
    @Min(1)
    @Max(10)
    private Integer score;
    public RatingRequest() {
    }
    public Integer getScore() {
        return score;
    }
    public void setScore(Integer score) {
        this.score = score;
    }

}
