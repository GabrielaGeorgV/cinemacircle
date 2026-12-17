package bg.cinemacircle.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import org.springframework.web.bind.annotation.*;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    private LocalValidatorFactoryBean validator;

    private static final String BASE_URL = "/api/test/errors";

    @BeforeEach
    void setUp() {
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestErrorController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @AfterEach
    void tearDown() {
        validator.close();
    }

    private ResultMatcher apiError(
            int expectedStatus,
            String expectedError,
            String expectedMessage
    ) {
        return result -> {
            status()
                    .is(expectedStatus)
                    .match(result);

            content()
                    .contentTypeCompatibleWith(
                            MediaType.APPLICATION_JSON
                    )
                    .match(result);

            jsonPath("$.status")
                    .value(expectedStatus)
                    .match(result);

            jsonPath("$.error")
                    .value(expectedError)
                    .match(result);

            jsonPath("$.message")
                    .value(expectedMessage)
                    .match(result);

            jsonPath("$.path")
                    .value(result.getRequest().getRequestURI())
                    .match(result);

            jsonPath("$.fieldErrors")
                    .isMap()
                    .match(result);
        };
    }

    @Test
    void shouldHandleInvalidRequestException() throws Exception {
        mockMvc.perform(
                        get(BASE_URL + "/invalid-request")
                )
                .andExpect(apiError(
                        400,
                        "Bad Request",
                        "Id must be positive"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHandleResourceNotFoundException()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/not-found")
                )
                .andExpect(apiError(
                        404,
                        "Not Found",
                        "Movie not found"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHandleConflictException() throws Exception {
        mockMvc.perform(
                        get(BASE_URL + "/conflict")
                )
                .andExpect(apiError(
                        409,
                        "Conflict",
                        "Review already exists"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHandleForbiddenOperationException()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/forbidden")
                )
                .andExpect(apiError(
                        403,
                        "Forbidden",
                        "Admin role is required"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHandleBadCredentialsException()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/bad-credentials")
                )
                .andExpect(apiError(
                        401,
                        "Unauthorized",
                        "Invalid credentials"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                )
                .andExpect(
                        content().string(
                                not(containsString(
                                        "Internal login details"
                                ))
                        )
                );
    }

    @Test
    void shouldHandleUnexpectedException()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/unexpected")
                )
                .andExpect(apiError(
                        500,
                        "Internal Server Error",
                        "Unexpected server error"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldNotTreatPlainIllegalArgumentExceptionAsBadRequest()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/illegal-argument")
                )
                .andExpect(apiError(
                        500,
                        "Internal Server Error",
                        "Unexpected server error"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHideInternalExceptionDetails()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/unexpected")
                )
                .andExpect(status().isInternalServerError())
                .andExpect(
                        content().string(
                                not(containsString(
                                        "Internal database details"
                                ))
                        )
                )
                .andExpect(
                        jsonPath("$.exception").doesNotExist()
                )
                .andExpect(
                        jsonPath("$.trace").doesNotExist()
                )
                .andExpect(
                        jsonPath("$.stackTrace").doesNotExist()
                );
    }

    @Test
    void shouldReturnValidationErrors()
            throws Exception {

        mockMvc.perform(
                        post(BASE_URL + "/validate")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "name": "",
                                            "score": null
                                        }
                                        """)
                )
                .andExpect(apiError(
                        400,
                        "Bad Request",
                        "Validation failed"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors.name")
                                .isNotEmpty()
                )
                .andExpect(
                        jsonPath("$.fieldErrors.score")
                                .isNotEmpty()
                );
    }

    @Test
    void shouldHandleMalformedJson() throws Exception {
        mockMvc.perform(
                        post(BASE_URL + "/validate")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("{\"name\":")
                )
                .andExpect(apiError(
                        400,
                        "Bad Request",
                        "Missing or invalid JSON body"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHandleMissingRequestBody()
            throws Exception {

        mockMvc.perform(
                        post(BASE_URL + "/validate")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                )
                .andExpect(apiError(
                        400,
                        "Bad Request",
                        "Missing or invalid JSON body"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHandleInvalidPathVariable()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/movie/abc")
                )
                .andExpect(apiError(
                        400,
                        "Bad Request",
                        "Invalid request parameter"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors.movieId")
                                .value("Invalid value")
                );
    }

    @Test
    void shouldHandleInvalidQueryParameter()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/pagination")
                                .param("page", "invalid")
                )
                .andExpect(apiError(
                        400,
                        "Bad Request",
                        "Invalid request parameter"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors.page")
                                .value("Invalid value")
                );
    }

    @Test
    void shouldHandleUnsupportedHttpMethod()
            throws Exception {

        mockMvc.perform(
                        post(BASE_URL + "/invalid-request")
                )
                .andExpect(apiError(
                        405,
                        "Method Not Allowed",
                        "Request could not be processed"
                ))
                .andExpect(
                        header().string(
                                "Allow",
                                containsString("GET")
                        )
                )
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldHandleUnsupportedMediaType()
            throws Exception {

        mockMvc.perform(
                        post(BASE_URL + "/validate")
                                .contentType(MediaType.TEXT_PLAIN)
                                .content("Invalid body")
                )
                .andExpect(apiError(
                        415,
                        "Unsupported Media Type",
                        "Request could not be processed"
                ))
                .andExpect(
                        jsonPath("$.fieldErrors").isEmpty()
                );
    }

    @Test
    void shouldExcludeQueryStringFromErrorPath()
            throws Exception {

        mockMvc.perform(
                        get(BASE_URL + "/pagination")
                                .param("page", "invalid")
                                .param("size", "10")
                )
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.path")
                                .value(BASE_URL + "/pagination")
                );
    }

    @RestController
    @RequestMapping(BASE_URL)
    static class TestErrorController {

        @GetMapping("/invalid-request")
        public void invalidRequest() {
            throw new InvalidRequestException(
                    "Id must be positive"
            );
        }

        @GetMapping("/not-found")
        public void notFound() {
            throw new ResourceNotFoundException(
                    "Movie not found"
            );
        }

        @GetMapping("/conflict")
        public void conflict() {
            throw new ConflictException(
                    "Review already exists"
            );
        }

        @GetMapping("/forbidden")
        public void forbidden() {
            throw new ForbiddenOperationException(
                    "Admin role is required"
            );
        }

        @GetMapping("/bad-credentials")
        public void badCredentials() {
            throw new BadCredentialsException(
                    "Internal login details"
            );
        }

        @GetMapping("/unexpected")
        public void unexpected() {
            throw new RuntimeException(
                    "Internal database details"
            );
        }

        @GetMapping("/illegal-argument")
        public void illegalArgument() {
            throw new IllegalArgumentException(
                    "Internal implementation error"
            );
        }

        @PostMapping("/validate")
        public void validate(
                @Valid @RequestBody TestRequest request
        ) {
        }

        @GetMapping("/movie/{movieId}")
        public Long movie(
                @PathVariable("movieId") Long movieId
        ) {
            return movieId;
        }

        @GetMapping("/pagination")
        public int pagination(
                @RequestParam("page") int page
        ) {
            return page;
        }
    }

    static class TestRequest {

        @NotBlank
        private String name;

        @NotNull
        private Integer score;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public Integer getScore() {
            return score;
        }

        public void setScore(Integer score) {
            this.score = score;
        }
    }
}