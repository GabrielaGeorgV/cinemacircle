package bg.cinemacircle.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class GenreRequest {
    @Schema(example = "mystery")
    @NotBlank
    @Size(max = 50)
    private String name;
    public GenreRequest() {
    }
    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }

}
