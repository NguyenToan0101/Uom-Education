package vn.uom.identity.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "parental_consent")
class ParentalConsent extends AssignedIdEntity {
    private UUID studentId;
    private UUID parentId;
    private String termsVersion;
    private Instant grantedAt;
    private Instant revokedAt;

    protected ParentalConsent() {}

    ParentalConsent(UUID studentId, UUID parentId, String termsVersion, Instant grantedAt) {
        this.studentId = studentId;
        this.parentId = parentId;
        this.termsVersion = termsVersion;
        this.grantedAt = grantedAt;
    }

    String getTermsVersion() { return termsVersion; }
    Instant getGrantedAt() { return grantedAt; }
    void revoke(Instant at) { this.revokedAt = at; }
}
