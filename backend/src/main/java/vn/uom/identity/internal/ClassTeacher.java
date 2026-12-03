package vn.uom.identity.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "class_teacher")
@IdClass(ClassTeacher.Key.class)
class ClassTeacher {
    @Id private UUID classId;
    @Id private UUID teacherId;
    private boolean homeroom;

    protected ClassTeacher() {}

    ClassTeacher(UUID classId, UUID teacherId, boolean homeroom) {
        this.classId = classId;
        this.teacherId = teacherId;
        this.homeroom = homeroom;
    }

    UUID getClassId() { return classId; }

    record Key(UUID classId, UUID teacherId) implements Serializable {
        Key() { this(null, null); }
    }
}
