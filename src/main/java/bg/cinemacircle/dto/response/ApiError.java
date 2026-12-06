package bg.cinemacircle.dto.response;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

public class ApiError {

    private int status;
    private String error;
    private String message;
    private String path;
    private Map<String, String> fieldErrors = Map.of();

    public ApiError() {
    }

    public ApiError(
            HttpStatusCode status,
            String message,
            String path,
            Map<String, String> fieldErrors
    ) {
        this.status = status.value();

        HttpStatus knownStatus =
                HttpStatus.resolve(this.status);

        this.error = knownStatus == null
                ? "HTTP error"
                : knownStatus.getReasonPhrase();

        this.message = message;
        this.path = path;
        this.fieldErrors = fieldErrors;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }

    public void setFieldErrors(
            Map<String, String> fieldErrors
    ) {
        this.fieldErrors = fieldErrors;
    }
}