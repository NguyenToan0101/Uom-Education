package vn.uom.shared.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import vn.uom.shared.api.ApiException;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Lấy {@link AuthPrincipal} của request hiện tại. */
public final class CurrentUser {
    private CurrentUser() {}

    public static AuthPrincipal get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return fromJwt(jwtAuth.getToken());
        }
        throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Bạn cần đăng nhập");
    }

    public static AuthPrincipal fromJwt(Jwt jwt) {
        String school = jwt.getClaimAsString("school");
        Set<Role> roles = JwtTokenService.rolesClaim(jwt.getClaim("roles")).stream()
                .map(Role::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
        return new AuthPrincipal(
                UUID.fromString(jwt.getSubject()),
                AuthPrincipal.Kind.valueOf(jwt.getClaimAsString("kind")),
                school == null ? null : UUID.fromString(school),
                roles);
    }
}
