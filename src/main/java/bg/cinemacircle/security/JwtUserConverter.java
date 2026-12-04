package bg.cinemacircle.security;

import bg.cinemacircle.model.AppUser;
import bg.cinemacircle.repository.UserRepository;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class JwtUserConverter implements Converter<Jwt, JwtAuthenticationToken> {

    private final UserRepository users;

    public JwtUserConverter(UserRepository users) {
        this.users = users;
    }

    @Override
    public JwtAuthenticationToken convert(Jwt jwt) {

        long userId;

        try {
            userId = Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw invalidToken();
        }

        if (userId < 1) {
            throw invalidToken();
        }

        AppUser user = users.findById(userId)
                .filter(AppUser::isEnabled)
                .orElseThrow(this::invalidToken);

        SimpleGrantedAuthority role =
                new SimpleGrantedAuthority(
                        "ROLE_" + user.getRole().name()
                );

        return new JwtAuthenticationToken(jwt, List.of(role));
    }

    private OAuth2AuthenticationException invalidToken() {
        return new OAuth2AuthenticationException("invalid_token");
    }
}