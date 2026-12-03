package vn.uom.identity.internal;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import vn.uom.shared.crypto.EncryptedStringConverter;
import vn.uom.shared.persistence.AssignedIdEntity;
import vn.uom.shared.security.Role;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** Tài khoản người lớn: giáo viên, tổ trưởng, phụ huynh, quản trị. */
@Entity
@Table(name = "user_account")
class UserAccount extends AssignedIdEntity {
    private UUID schoolId;
    private String email;
    private String passwordHash;
    private String displayName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "phone_enc")
    private String phone;

    private String status = "ACTIVE";

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_role", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role")
    @Enumerated(EnumType.STRING)
    private Set<Role> roles = EnumSet.noneOf(Role.class);

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    protected UserAccount() {}

    UserAccount(UUID schoolId, String email, String passwordHash, String displayName, Set<Role> roles) {
        this.schoolId = schoolId;
        this.email = email.trim().toLowerCase();
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.roles = EnumSet.copyOf(roles);
    }

    UUID getSchoolId() { return schoolId; }
    String getEmail() { return email; }
    String getPasswordHash() { return passwordHash; }
    String getDisplayName() { return displayName; }
    Set<Role> getRoles() { return roles; }
    boolean isActive() { return "ACTIVE".equals(status); }
    void setPhone(String phone) { this.phone = phone; }
    void setPasswordHash(String hash) { this.passwordHash = hash; }
    void addRole(Role role) { this.roles.add(role); }
}
