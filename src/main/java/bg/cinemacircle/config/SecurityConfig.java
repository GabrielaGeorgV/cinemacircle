package bg.cinemacircle.config;

import bg.cinemacircle.security.JwtUserConverter;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtUserConverter jwtUsers) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)

                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS))

                .authorizeHttpRequests(auth -> auth

                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR)
                        .permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/register",
                                "/api/auth/login")
                        .permitAll()

                        .requestMatchers(
                                HttpMethod.GET,
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml",
                                "/actuator/health")
                        .permitAll()

                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/genres",
                                "/api/movies",
                                "/api/movies/top-rated",
                                "/api/movies/{movieId}",
                                "/api/movies/{movieId}/ratings",
                                "/api/movies/{movieId}/reviews")
                        .permitAll()

                        .anyRequest()
                        .authenticated()
                )

                .exceptionHandling(errors -> errors

                        .authenticationEntryPoint(
                                (req, res, ex) ->
                                        unauthorized(res))

                        .accessDeniedHandler(
                                (req, res, ex) ->
                                        writeError(
                                                res,
                                                403,
                                                "Forbidden",
                                                "Access denied"))
                )

                .oauth2ResourceServer(oauth -> oauth

                        .authenticationEntryPoint(
                                (req, res, ex) ->
                                        unauthorized(res))

                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(jwtUsers))
                );

        return http.build();
    }

    private void unauthorized(
            HttpServletResponse response) throws IOException {

        response.setHeader(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer"
        );

        writeError(
                response,
                401,
                "Unauthorized",
                "Authentication required"
        );
    }

    private void writeError(
            HttpServletResponse response,
            int status,
            String error,
            String message) throws IOException {

        response.setStatus(status);

        response.setContentType(
                MediaType.APPLICATION_JSON_VALUE
        );

        response.getWriter().write("""
                {"status":%d,"error":"%s","message":"%s"}
                """.formatted(status, error, message));
    }
}