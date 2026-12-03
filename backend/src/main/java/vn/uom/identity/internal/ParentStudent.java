package vn.uom.identity.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "parent_student")
@IdClass(ParentStudent.Key.class)
class ParentStudent {
    @Id private UUID parentId;
    @Id private UUID studentId;
    private String relationship = "PARENT";

    protected ParentStudent() {}

    ParentStudent(UUID parentId, UUID studentId) {
        this.parentId = parentId;
        this.studentId = studentId;
    }

    UUID getParentId() { return parentId; }
    UUID getStudentId() { return studentId; }

    record Key(UUID parentId, UUID studentId) implements Serializable {
        Key() { this(null, null); }
    }
}
