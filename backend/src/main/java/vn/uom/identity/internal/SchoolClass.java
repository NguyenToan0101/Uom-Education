package vn.uom.identity.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "school_class")
class SchoolClass extends AssignedIdEntity {
    private UUID schoolId;
    private String name;
    private int gradeLevel;
    private String schoolYear;
    private String classCode;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    protected SchoolClass() {}

    SchoolClass(UUID schoolId, String name, int gradeLevel, String schoolYear, String classCode) {
        if (gradeLevel < 1 || gradeLevel > 5) throw new IllegalArgumentException("gradeLevel 1..5");
        this.schoolId = schoolId;
        this.name = name;
        this.gradeLevel = gradeLevel;
        this.schoolYear = schoolYear;
        this.classCode = classCode;
    }

    UUID getSchoolId() { return schoolId; }
    String getName() { return name; }
    int getGradeLevel() { return gradeLevel; }
    String getSchoolYear() { return schoolYear; }
    String getClassCode() { return classCode; }
}
