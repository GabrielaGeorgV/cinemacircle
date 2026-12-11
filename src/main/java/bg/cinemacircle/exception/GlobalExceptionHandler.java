package bg.cinemacircle.exception;

import bg.cinemacircle.dto.response.ApiError;

import jakarta.servlet.http.HttpServletRequest;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler
        extends ResponseEntityExceptionHandler {

    private static final Logger LOG =
            LoggerFactory.getLogger(
                    GlobalExceptionHandler.class
            );

    // HTTP 400 - Invalid request

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ApiError> invalidRequest(
            InvalidRequestException ex,
            HttpServletRequest request
    ) {
        return response(
                HttpStatus.BAD_REQUEST,
                ex.getMessage(),
                request
        );
    }

    // HTTP 404 - Resource not found

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> notFound(
            ResourceNotFoundException ex,
            HttpServletRequest request
    ) {
        return response(
                HttpStatus.NOT_FOUND,
                ex.getMessage(),
                request
        );
    }

    // HTTP 409 - Business conflict

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> conflict(
            ConflictException ex,
            HttpServletRequest request
    ) {
        return response(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                request
        );
    }

    // HTTP 403 - Forbidden operation

    @ExceptionHandler(ForbiddenOperationException.class)
    public ResponseEntity<ApiError> forbidden(
            ForbiddenOperationException ex,
            HttpServletRequest request
    ) {
        return response(
                HttpStatus.FORBIDDEN,
                ex.getMessage(),
                request
        );
    }

    // HTTP 401 - Invalid credentials

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiError> badCredentials(
            HttpServletRequest request
    ) {
        return response(
                HttpStatus.UNAUTHORIZED,
                "Invalid credentials",
                request
        );
    }

    // HTTP 500 - Unexpected server error

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(
            Exception ex,
            HttpServletRequest request
    ) {
        LOG.error("Unhandled API exception", ex);

        return response(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Unexpected server error",
                request
        );
    }

    // Standard Spring MVC exceptions

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex,
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {

        String message =
                "Request could not be processed";

        Map<String, String> fields =
                new LinkedHashMap<>();

        // Bean Validation errors

        if (ex instanceof MethodArgumentNotValidException invalid) {

            message = "Validation failed";

            for (FieldError field :
                    invalid.getBindingResult().getFieldErrors()) {

                String text = field.getDefaultMessage();

                if (field.isBindingFailure() || text == null) {
                    text = "Invalid value";
                }

                fields.putIfAbsent(
                        field.getField(),
                        text
                );
            }

            if (!invalid.getBindingResult()
                    .getGlobalErrors().isEmpty()) {

                fields.put(
                        "_request",
                        "Invalid request"
                );
            }

            // Missing or malformed JSON body

        } else if (
                ex instanceof HttpMessageNotReadableException
        ) {

            message = "Missing or invalid JSON body";

            // Invalid request parameter type

        } else if (
                ex instanceof MethodArgumentTypeMismatchException mismatch
        ) {

            message = "Invalid request parameter";

            fields.put(
                    mismatch.getName(),
                    "Invalid value"
            );

            // Nonexistent endpoint

        } else if (
                status.isSameCodeAs(HttpStatus.NOT_FOUND)
        ) {

            message = "Endpoint not found";

            // Unexpected MVC server errors

        } else if (status.is5xxServerError()) {

            LOG.error(
                    "Spring MVC failed to process a request",
                    ex
            );

            message = "Unexpected server error";
        }

        ServletWebRequest servlet =
                (ServletWebRequest) request;

        String path =
                servlet.getRequest().getRequestURI();

        ApiError error = new ApiError(
                status,
                message,
                path,
                fields
        );

        HttpHeaders jsonHeaders = new HttpHeaders();

        jsonHeaders.putAll(headers);

        jsonHeaders.setContentType(
                MediaType.APPLICATION_JSON
        );

        return super.handleExceptionInternal(
                ex,
                error,
                jsonHeaders,
                status,
                request
        );
    }

    // Common response builder

    private ResponseEntity<ApiError> response(
            HttpStatus status,
            String message,
            HttpServletRequest request
    ) {

        ApiError error = new ApiError(
                status,
                message,
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity
                .status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(error);
    }
}
