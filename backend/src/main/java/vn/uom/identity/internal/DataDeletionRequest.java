package vn.uom.identity.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.UUID;

/** Yêu cầu xóa dữ liệu của phụ huynh. Quản trị trường xử lý; job xóa/ẩn danh hóa làm ở bước sau. */
@Entity
@Table(name = "data_deletion_request")
class DataDeletionRequest extends AssignedIdEntity {
    private UUID studentId;
    private UUID requestedBy;
    private String reason;
    private String status = "PENDING";
    private Instant requestedAt;
    private Instant completedAt;

    protected DataDeletionRequest() {}

    DataDeletionRequest(UUID studentId, UUID requestedBy, String reason, Instant at) {
        this.studentId = studentId;
        this.requestedBy = requestedBy;
        this.reason = reason;
        this.requestedAt = at;
    }

    String getStatus() { return status; }
}
