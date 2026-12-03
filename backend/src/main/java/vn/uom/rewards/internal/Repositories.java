package vn.uom.rewards.internal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface RewardSummaryRepository extends JpaRepository<RewardSummary, UUID> {
    @Modifying
    @Query(value = "insert into student_reward_summary (student_id) values (?1) on conflict do nothing", nativeQuery = true)
    void ensureExists(UUID studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from RewardSummary s where s.studentId = ?1")
    Optional<RewardSummary> findForUpdate(UUID studentId);
}

/** Truy cập bảng sổ sao / huy hiệu bằng SQL thuần – đơn giản và idempotent nhờ ON CONFLICT. */
interface RewardLedgerRepository extends Repository<RewardSummary, UUID> {

    /** @return 1 nếu vừa cộng, 0 nếu sự kiện này đã được cộng sao trước đó. */
    @Modifying
    @Query(value = """
            insert into star_ledger (student_id, amount, reason, source_event_id) values (?1, ?2, ?3, ?4)
            on conflict (source_event_id, reason) do nothing""", nativeQuery = true)
    int addStars(UUID studentId, int amount, String reason, Long sourceEventId);

    /** @return 1 nếu vừa trao, 0 nếu đã có. */
    @Modifying
    @Query(value = "insert into student_badge (student_id, badge_code, awarded_at) values (?1, ?2, ?3) on conflict do nothing",
            nativeQuery = true)
    int awardBadge(UUID studentId, String badgeCode, Instant at);

    @Query(value = """
            select b.code, b.name, b.description, b.icon, sb.awarded_at
            from student_badge sb join badge b on b.code = sb.badge_code
            where sb.student_id = ?1 order by sb.awarded_at""", nativeQuery = true)
    List<Object[]> badgesOf(UUID studentId);

    @Query(value = "select name from badge where code = ?1", nativeQuery = true)
    String badgeName(String code);
}
