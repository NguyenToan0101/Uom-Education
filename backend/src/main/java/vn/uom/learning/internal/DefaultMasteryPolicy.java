package vn.uom.learning.internal;

import org.springframework.stereotype.Component;
import vn.uom.learning.MasteryLevel;
import vn.uom.learning.MasteryPolicy;
import vn.uom.learning.MasteryState;

import java.time.Duration;
import java.time.Instant;

/**
 * Chính sách mặc định (đơn giản, dễ giải thích cho giáo viên):
 * <ul>
 *   <li>Xét 10 câu gần nhất của kỹ năng. Từ 5 câu trở lên và đúng ≥ 80% → THÀNH THẠO.</li>
 *   <li>Đang thành thạo mà tỉ lệ gần đây &lt; 60% → CẦN ÔN.</li>
 *   <li>Ôn giãn cách: lần ôn đầu sau 1 ngày; mỗi lần ôn đúng khi đến hạn → khoảng cách ×2 (tối đa 60 ngày);
 *       ôn sai → CẦN ÔN, khoảng cách về 1 ngày.</li>
 * </ul>
 */
@Component
class DefaultMasteryPolicy implements MasteryPolicy {
    static final int WINDOW = 10;
    static final int MIN_ANSWERS = 5;
    static final double MASTER_AT = 0.8;
    static final double REVIEW_BELOW = 0.6;
    static final int MAX_INTERVAL_DAYS = 60;

    @Override
    public MasteryState next(MasteryState s, boolean correct, Instant at) {
        String recent = s.recentResults() + (correct ? '1' : '0');
        if (recent.length() > MasteryState.MAX_RECENT) recent = recent.substring(recent.length() - MasteryState.MAX_RECENT);
        int attempts = s.attempts() + 1;
        int totalCorrect = s.correct() + (correct ? 1 : 0);

        boolean everMastered = s.level() == MasteryLevel.MASTERED || s.level() == MasteryLevel.NEEDS_REVIEW;
        boolean reviewIsDue = s.level() == MasteryLevel.MASTERED && s.nextReviewAt() != null && !at.isBefore(s.nextReviewAt());
        if (reviewIsDue) {
            // Câu trả lời này chính là lượt ôn đến hạn.
            if (correct) {
                int interval = Math.min(Math.max(1, s.reviewIntervalDays()) * 2, MAX_INTERVAL_DAYS);
                return new MasteryState(attempts, totalCorrect, recent, MasteryLevel.MASTERED, interval, at.plus(Duration.ofDays(interval)));
            }
            return new MasteryState(attempts, totalCorrect, recent, MasteryLevel.NEEDS_REVIEW, 1, at.plus(Duration.ofDays(1)));
        }

        String window = recent.length() > WINDOW ? recent.substring(recent.length() - WINDOW) : recent;
        double rate = window.chars().filter(c -> c == '1').count() / (double) window.length();

        // Đang "cần ôn" thì phải trả lời ĐÚNG mới quay lại "thành thạo" (không lên mức ngay sau một câu sai).
        boolean canMaster = s.level() != MasteryLevel.NEEDS_REVIEW || correct;
        if (window.length() >= MIN_ANSWERS && rate >= MASTER_AT && canMaster) {
            if (s.level() == MasteryLevel.MASTERED) {
                return new MasteryState(attempts, totalCorrect, recent, MasteryLevel.MASTERED, s.reviewIntervalDays(), s.nextReviewAt());
            }
            return new MasteryState(attempts, totalCorrect, recent, MasteryLevel.MASTERED, 1, at.plus(Duration.ofDays(1)));
        }
        if (everMastered && (s.level() == MasteryLevel.NEEDS_REVIEW || rate < REVIEW_BELOW)) {
            return new MasteryState(attempts, totalCorrect, recent, MasteryLevel.NEEDS_REVIEW, 1, at.plus(Duration.ofDays(1)));
        }
        if (s.level() == MasteryLevel.MASTERED) {
            return new MasteryState(attempts, totalCorrect, recent, MasteryLevel.MASTERED, s.reviewIntervalDays(), s.nextReviewAt());
        }
        return new MasteryState(attempts, totalCorrect, recent, MasteryLevel.LEARNING, 0, null);
    }
}
