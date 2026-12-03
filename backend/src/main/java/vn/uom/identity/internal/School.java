package vn.uom.identity.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "school")
class School extends AssignedIdEntity {
    private String code;
    private String name;
    private String province;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> settings = new HashMap<>();

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    protected School() {}

    School(String code, String name, String province) {
        this.code = code;
        this.name = name;
        this.province = province;
    }

    String getCode() { return code; }
    String getName() { return name; }
    Map<String, Object> getSettings() { return settings; }
}
