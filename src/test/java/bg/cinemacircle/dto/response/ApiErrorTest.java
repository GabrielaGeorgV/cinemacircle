package bg.cinemacircle.dto.response;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApiErrorTest {

    @Test
    void shouldCreateBadRequestError() {
        ApiError error = new ApiError(
                HttpStatus.BAD_REQUEST,
                "Validation failed",
                "/api/auth/register",
                Map.of("email", "Invalid email")
        );

        assertEquals(400, error.getStatus());
        assertEquals("Bad Request", error.getError());
        assertEquals("Validation failed", error.getMessage());
        assertEquals("/api/auth/register", error.getPath());

        assertEquals(
                Map.of("email", "Invalid email"),
                error.getFieldErrors()
        );
    }

    @Test
    void shouldCreateNotFoundError() {
        ApiError error = new ApiError(
                HttpStatus.NOT_FOUND,
                "Movie not found",
                "/api/movies/999",
                Map.of()
        );

        assertEquals(404, error.getStatus());
        assertEquals("Not Found", error.getError());
        assertEquals("Movie not found", error.getMessage());
        assertEquals("/api/movies/999", error.getPath());
        assertTrue(error.getFieldErrors().isEmpty());
    }

    @Test
    void shouldResolveStandardHttpStatusNames() {
        Map<HttpStatus, String> statuses = Map.of(
                HttpStatus.BAD_REQUEST, "Bad Request",
                HttpStatus.UNAUTHORIZED, "Unauthorized",
                HttpStatus.FORBIDDEN, "Forbidden",
                HttpStatus.NOT_FOUND, "Not Found",
                HttpStatus.CONFLICT, "Conflict",
                HttpStatus.METHOD_NOT_ALLOWED, "Method Not Allowed",
                HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported Media Type",
                HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error"
        );

        statuses.forEach((status, expectedName) -> {
            ApiError error = new ApiError(
                    status,
                    "Test message",
                    "/api/test",
                    Map.of()
            );

            assertEquals(status.value(), error.getStatus());
            assertEquals(expectedName, error.getError());
        });
    }

    @Test
    void shouldUseFallbackForUnknownHttpStatus() {
        ApiError error = new ApiError(
                HttpStatusCode.valueOf(499),
                "Unknown HTTP status",
                "/api/test",
                Map.of()
        );

        assertEquals(499, error.getStatus());
        assertEquals("HTTP error", error.getError());
        assertEquals("Unknown HTTP status", error.getMessage());
        assertEquals("/api/test", error.getPath());
        assertTrue(error.getFieldErrors().isEmpty());
    }

    @Test
    void shouldStoreMultipleFieldErrors() {
        Map<String, String> fields = Map.of(
                "username", "Username is required",
                "email", "Invalid email",
                "password", "Password is too short"
        );

        ApiError error = new ApiError(
                HttpStatus.BAD_REQUEST,
                "Validation failed",
                "/api/auth/register",
                fields
        );

        assertEquals(3, error.getFieldErrors().size());

        assertEquals(
                "Username is required",
                error.getFieldErrors().get("username")
        );

        assertEquals(
                "Invalid email",
                error.getFieldErrors().get("email")
        );

        assertEquals(
                "Password is too short",
                error.getFieldErrors().get("password")
        );
    }

    @Test
    void shouldInitializeEmptyFieldErrorsByDefault() {
        ApiError error = new ApiError();

        assertNotNull(error.getFieldErrors());
        assertTrue(error.getFieldErrors().isEmpty());
    }

    @Test
    void shouldAllowSettingAllProperties() {
        ApiError error = new ApiError();

        error.setStatus(409);
        error.setError("Conflict");
        error.setMessage("Review already exists");
        error.setPath("/api/movies/1/reviews");
        error.setFieldErrors(Map.of());

        assertEquals(409, error.getStatus());
        assertEquals("Conflict", error.getError());
        assertEquals("Review already exists", error.getMessage());
        assertEquals("/api/movies/1/reviews", error.getPath());
        assertTrue(error.getFieldErrors().isEmpty());
    }
}
