package bg.cinemacircle.controller;

import bg.cinemacircle.integration.TestDatabaseInitializer;

import com.jayway.jsonpath.JsonPath;

import jakarta.servlet.Filter;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ContextConfiguration(initializers = TestDatabaseInitializer.class)
public class OpenApiDocumentationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    private ResultActions apiDocs() throws Exception {
        return mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    void documentationShouldBePublicAndUseJwt() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.info.title").value("CinemaCircle API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme")
                        .value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists());
    }

    @Test
    void publicOperationsShouldNotRequireToken() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/genres'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/movies'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/movies/top-rated'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/movies/{movieId}'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/movies/{movieId}/ratings'].get.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/movies/{movieId}/reviews'].get.security").isEmpty())
                // protected operations keep the global JWT requirement
                .andExpect(jsonPath("$.paths['/api/users/me'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/admin/movies'].post.security").doesNotExist());
    }

    @Test
    void everyOperationShouldBeDescribed() throws Exception {
        String body = apiDocs()
                .andReturn()
                .getResponse()
                .getContentAsString();

        List<Map<String, Object>> operations = JsonPath.read(body, "$.paths.*.*");

        assertEquals(34, operations.size());

        for (Map<String, Object> operation : operations) {
            assertNotNull(operation.get("summary"), operation.toString());
            assertNotNull(operation.get("tags"), operation.toString());

            Map<?, ?> responses = (Map<?, ?>) operation.get("responses");
            assertTrue(responses.keySet().stream().anyMatch(code -> code.toString().startsWith("2")),
                    operation.toString());
        }
    }

    @Test
    void searchFiltersShouldBeSeparateParameters() throws Exception {
        apiDocs()
                .andExpect(jsonPath("$.paths['/api/movies'].get.parameters[*].name",
                        containsInAnyOrder("title", "year", "genreId", "minScore", "page", "size")));
    }

    @Test
    void errorResponsesShouldUseApiError() throws Exception {
        String schema = "#/components/schemas/ApiError";

        apiDocs()
                .andExpect(jsonPath("$.paths['/api/movies/{movieId}'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/movies/{movieId}'].get.responses['404']"
                        + ".content['application/json'].schema['$ref']").value(schema))
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.responses['409']"
                        + ".content['application/json'].schema['$ref']").value(schema))
                .andExpect(jsonPath("$.paths['/api/admin/genres/{genreId}'].delete.responses['403']"
                        + ".content['application/json'].schema['$ref']").value(schema));
    }
}
