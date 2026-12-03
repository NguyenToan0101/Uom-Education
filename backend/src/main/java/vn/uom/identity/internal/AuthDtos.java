package vn.uom.identity.internal;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class AuthDtos {
    private AuthDtos() {}

    record AnimalOption(String code, String label) {}

    record RosterEntry(UUID studentId, String givenName, String avatar) {}

    record ClassRoster(String className, int gradeLevel, List<RosterEntry> students) {}

    record PictureLoginRequest(@NotBlank String classCode, @NotNull UUID studentId,
                               @NotNull @Size(min = 2, max = 2) List<String> animals) {}

    record QrLoginRequest(@NotBlank @Size(max = 100) String token) {}

    record AdultLoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    record StudentProfile(UUID id, String givenName, String avatar, int gradeLevel, String className) {}

    record StudentLoginResponse(String accessToken, Instant expiresAt, StudentProfile student) {}

    record AdultProfile(UUID id, String displayName, Set<String> roles) {}

    record AdultLoginResponse(String accessToken, Instant expiresAt, AdultProfile user) {}
}
