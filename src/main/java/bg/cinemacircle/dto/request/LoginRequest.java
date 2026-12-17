package bg.cinemacircle.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class LoginRequest {
        @Schema(example = "maria@example.com")
        @NotBlank
        @Email
        @Size(max = 254)
        private String email;
        @Schema(example = "Password123")
        @NotBlank
        @Size(max = 64)
        private String password;
        public LoginRequest() {
        }
        public String getEmail() {
            return email;
        }
        public void setEmail(String email) {
            this.email = email;
        }
        public String getPassword() {
            return password;
        }
        public void setPassword(String password) {
            this.password = password;
        }

    }
