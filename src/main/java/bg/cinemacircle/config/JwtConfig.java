package bg.cinemacircle.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
public class JwtConfig {

    public static final String ISSUER = "cinemacircle";

    @Bean
    public SecretKey jwtKey(
            @Value("${app.jwt.secret}") String encodedKey) {

        byte[] keyBytes;

        try {
            keyBytes = Base64.getDecoder().decode(encodedKey);

        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "JWT key must be valid Base64"
            );
        }

        if (keyBytes.length != 32) {
            throw new IllegalStateException(
                    "JWT key must contain 32 bytes"
            );
        }

        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtKey) {

        return new NimbusJwtEncoder(
                new ImmutableSecret<>(jwtKey)
        );
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtKey) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(jwtKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<Jwt>(
                        new JwtIssuerValidator(ISSUER),
                        new JwtTimestampValidator(Duration.ZERO),
                        new JwtClaimValidator<Instant>(
                                "exp", Objects::nonNull
                        )
                )
        );

        return decoder;
    }
}