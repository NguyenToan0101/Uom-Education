package vn.uom.shared.security;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Phát hành JWT (HS256). Claims: sub, kind, school, roles. */
@Service
public class JwtTokenService {
    public static final String ISSUER = "uom";

    private final JwtEncoder encoder;
    private final SecurityProperties props;
    private final Clock clock;

    public JwtTokenService(JwtEncoder encoder, SecurityProperties props, Clock clock) {
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
    }

    public IssuedToken issue(AuthPrincipal p) {
        Duration ttl = p.isStudent() ? props.studentTokenTtl() : props.adultTokenTtl();
        Instant now = clock.instant();
        Instant exp = now.plus(ttl);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(p.id().toString())
                .issuedAt(now)
                .expiresAt(exp)
                .claim("kind", p.kind().name())
                .claim("roles", p.roles().stream().map(Enum::name).sorted().toList());
        if (p.schoolId() != null) {
            claims.claim("school", p.schoolId().toString());
        }
        String value = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
        return new IssuedToken(value, exp);
    }

    public record IssuedToken(String accessToken, Instant expiresAt) {}

    static List<String> rolesClaim(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
