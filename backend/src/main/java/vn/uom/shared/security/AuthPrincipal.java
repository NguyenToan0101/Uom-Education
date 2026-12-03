package vn.uom.shared.security;

import java.util.Set;
import java.util.UUID;

/**
 * Người đang gọi API, dựng từ JWT. {@code schoolId} có thể null với SYSTEM_ADMIN.
 */
public record AuthPrincipal(UUID id, Kind kind, UUID schoolId, Set<Role> roles) {

    public enum Kind { STUDENT, USER }

    public boolean has(Role role) {
        return roles.contains(role);
    }

    public boolean isStudent() {
        return kind == Kind.STUDENT;
    }
}
