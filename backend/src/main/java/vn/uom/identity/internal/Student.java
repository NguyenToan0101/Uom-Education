package vn.uom.identity.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import vn.uom.shared.crypto.EncryptedStringConverter;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "student")
class Student extends AssignedIdEntity {
    private UUID schoolId;
    private UUID classId;
    private String givenName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "full_name_enc")
    private String fullName;

    private String avatar;

    /** Dạng "MEO>CHO" (xem {@link PicturePassword}), mã hóa khi lưu. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "picture_password_enc")
    private String picturePassword;

    private String qrTokenHash;
    private String status = "ACTIVE";

    @Column(insertable = false, updatable = false)
    private Instant createdAt;
    private Instant deletedAt;

    protected Student() {}

    Student(UUID schoolId, UUID classId, String givenName, String fullName, String avatar, PicturePassword pw) {
        this.schoolId = schoolId;
        this.classId = classId;
        this.givenName = givenName;
        this.fullName = fullName;
        this.avatar = avatar;
        this.picturePassword = pw.encode();
    }

    UUID getSchoolId() { return schoolId; }
    UUID getClassId() { return classId; }
    String getGivenName() { return givenName; }
    String getFullName() { return fullName; }
    String getAvatar() { return avatar; }
    PicturePassword getPicturePassword() { return PicturePassword.decode(picturePassword); }
    boolean isActive() { return "ACTIVE".equals(status) && deletedAt == null; }

    void setPicturePassword(PicturePassword pw) { this.picturePassword = pw.encode(); }
    void setQrTokenHash(String hash) { this.qrTokenHash = hash; }
}
