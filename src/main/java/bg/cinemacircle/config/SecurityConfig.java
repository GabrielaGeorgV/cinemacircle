package bg.cinemacircle.config;

import bg.cinemacircle.dto.response.ApiError;
import bg.cinemacircle.security.JwtUserConverter;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;

import tools.jackson.databind.ObjectMapper;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtUserConverter jwtUsers,
            ObjectMapper json
    ) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)

                .formLogin(AbstractHttpConfigurer::disable)

                .httpBasic(AbstractHttpConfigurer::disable)

                .logout(AbstractHttpConfigurer::disable)

                .requestCache(AbstractHttpConfigurer::disable)

                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR
                        )
                        .permitAll()

                        // Public authentication endpoints

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/register",
                                "/api/auth/login"
                        )
                        .permitAll()

                        // Public Swagger and health endpoints

                        .requestMatchers(
                                HttpMethod.GET,
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml",
                                "/actuator/health"
                        )
                        .permitAll()

                        // Administrative endpoints

                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")

                        // Public movie and genre endpoints

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/genres",
                                "/api/movies",
                                "/api/movies/top-rated",
                                "/api/movies/{movieId}",
                                "/api/movies/{movieId}/ratings",
                                "/api/movies/{movieId}/reviews"
                        )
                        .permitAll()

                        // All other endpoints require authentication

                        .anyRequest()
                        .authenticated()
                )

                // Standardized security error responses

                .exceptionHandling(errors -> errors

                        .authenticationEntryPoint(
                                (req, res, ex) ->
                                        unauthorized(req, res, json)
                        )

                        .accessDeniedHandler(
                                (req, res, ex) ->
                                        writeError(
                                                req,
                                                res,
                                                json,
                                                HttpStatus.FORBIDDEN,
                                                "Access denied"
                                        )
                        )
                )

                // JWT authentication

                .oauth2ResourceServer(oauth -> oauth

                        .authenticationEntryPoint(
                                (req, res, ex) ->
                                        unauthorized(req, res, json)
                        )

                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(jwtUsers)
                        )
                );

        return http.build();
    }

    // HTTP 401 - Authentication required

    private void unauthorized(
            HttpServletRequest request,
            HttpServletResponse response,
            ObjectMapper json
    ) throws IOException {

        response.setHeader(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer"
        );

        writeError(
                request,
                response,
                json,
                HttpStatus.UNAUTHORIZED,
                "Authentication required"
        );
    }

    // Common security error response

    private void writeError(
            HttpServletRequest request,
            HttpServletResponse response,
            ObjectMapper json,
            HttpStatus status,
            String message
    ) throws IOException {

        ApiError error = new ApiError(
                status,
                message,
                request.getRequestURI(),
                Map.of()
        );

        response.setStatus(status.value());

        response.setContentType(
                MediaType.APPLICATION_JSON_VALUE
        );

        json.writeValue(
                response.getOutputStream(),
                error
        );
    }
}