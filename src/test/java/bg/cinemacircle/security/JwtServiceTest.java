package bg.cinemacircle.security;

import bg.cinemacircle.config.JwtConfig;
import bg.cinemacircle.dto.response.AuthResponse;

import java.time.Instant;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtEncoder encoder;
    private JwtDecoder decoder;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {

        SecretKey key = new SecretKeySpec(
                new byte[32],
                "HmacSHA256"
        );

        JwtConfig config = new JwtConfig();

        encoder = config.jwtEncoder(key);
        decoder = config.jwtDecoder(key);

        jwtService = new JwtService(encoder);
    }

    @Test
    void shouldGenerateValidToken() {

        AuthResponse response = jwtService.issueToken(2L);

        assertNotNull(response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(3600L, response.getExpiresIn());

        Jwt jwt = decoder.decode(response.getAccessToken());

        assertEquals("2", jwt.getSubject());

        assertEquals(
                JwtConfig.ISSUER,
                jwt.getClaimAsString("iss")
        );

        assertNotNull(jwt.getIssuedAt());
        assertNotNull(jwt.getExpiresAt());
    }

    @Test
    void shouldRejectExpiredToken() {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject("2")
                .issuedAt(now.minusSeconds(7200))
                .expiresAt(now.minusSeconds(3600))
                .build();

        String token = encode(claims);

        assertThrows(
                JwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    void shouldRejectTokenWithWrongIssuer() {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("wrong-issuer")
                .subject("2")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .build();

        String token = encode(claims);

        assertThrows(
                JwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    void shouldRejectTokenWithoutExpiration() {

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject("2")
                .issuedAt(Instant.now())
                .build();

        String token = encode(claims);

        assertThrows(
                JwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    void shouldRejectTokenSignedWithDifferentKey() {

        byte[] keyBytes = new byte[32];

        keyBytes[0] = 1;

        SecretKey differentKey = new SecretKeySpec(
                keyBytes,
                "HmacSHA256"
        );

        JwtEncoder differentEncoder =
                new JwtConfig().jwtEncoder(differentKey);

        JwtService differentService =
                new JwtService(differentEncoder);

        String token = differentService
                .issueToken(2L)
                .getAccessToken();

        assertThrows(
                JwtException.class,
                () -> decoder.decode(token)
        );
    }

    private String encode(JwtClaimsSet claims) {

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return encoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}
