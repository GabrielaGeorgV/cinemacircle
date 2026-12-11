package bg.cinemacircle.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ReviewRequest {
        @Schema(example = "A beautiful story with a great ending.")
        @NotBlank
        @Size(min = 10, max = 5000)
        private String content;
        public ReviewRequest() {
        }
        public String getContent() {
            return content;
        }
        public void setContent(String content) {
            this.content = content;
        }
}
