package vn.uom.shared.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.util.Objects;
import java.util.UUID;

/**
 * Thực thể có UUID sinh ở ứng dụng. Cài {@link Persistable} để Spring Data biết bản ghi mới
 * (persist thẳng, không SELECT trước như khi id khác null).
 */
@MappedSuperclass
public abstract class AssignedIdEntity implements Persistable<UUID> {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Transient
    private boolean isNew = true;

    protected AssignedIdEntity() {
        this.id = UUID.randomUUID();
    }

    @Override
    public UUID getId() { return id; }

    @Override
    public boolean isNew() { return isNew; }

    @PostLoad
    @PostPersist
    void markNotNew() { this.isNew = false; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof AssignedIdEntity other && getClass() == other.getClass()
                && Objects.equals(id, other.id));
    }

    @Override
    public int hashCode() { return Objects.hashCode(id); }
}
