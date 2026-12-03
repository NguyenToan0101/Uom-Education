package vn.uom.wellbeing.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "screen_time_limit")
class ScreenTimeLimit {
    @Id UUID studentId;
    int dailyMinutes;
    UUID setBy;
    Instant updatedAt;

    protected ScreenTimeLimit() {}

    ScreenTimeLimit(UUID studentId, int dailyMinutes, UUID setBy, Instant now) {
        this.studentId = studentId;
        this.dailyMinutes = dailyMinutes;
        this.setBy = setBy;
        this.updatedAt = now;
    }
}

@Entity
@Table(name = "daily_usage")
@IdClass(DailyUsage.Key.class)
class DailyUsage {
    @Id UUID studentId;
    @Id LocalDate usageDate;
    int seconds;
    Instant lastHeartbeatAt;

    protected DailyUsage() {}

    record Key(UUID studentId, LocalDate usageDate) implements Serializable {}
}

interface ScreenTimeLimitRepository extends JpaRepository<ScreenTimeLimit, UUID> {}

interface DailyUsageRepository extends JpaRepository<DailyUsage, DailyUsage.Key> {
    @Modifying
    @Query(value = "insert into daily_usage (student_id, usage_date) values (?1, ?2) on conflict do nothing", nativeQuery = true)
    void ensureExists(UUID studentId, LocalDate date);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from DailyUsage u where u.studentId = ?1 and u.usageDate = ?2")
    Optional<DailyUsage> findForUpdate(UUID studentId, LocalDate date);

    List<DailyUsage> findByStudentIdAndUsageDateGreaterThanEqualOrderByUsageDate(UUID studentId, LocalDate from);
}
