package vn.uom.learning;

import java.time.Instant;

/**
 * Trạng thái thành thạo của một học sinh với một kỹ năng.
 * @param recentResults chuỗi kết quả gần nhất, '1' đúng / '0' sai, mới nhất ở cuối (tối đa {@link #MAX_RECENT})
 */
public record MasteryState(int attempts, int correct, String recentResults, MasteryLevel level,
                           int reviewIntervalDays, Instant nextReviewAt) {
    public static final int MAX_RECENT = 20;

    public static MasteryState initial() {
        return new MasteryState(0, 0, "", MasteryLevel.NOT_STARTED, 0, null);
    }

    /** "Cần ôn" theo nghĩa hiển thị: đánh dấu cần ôn, hoặc đã đến hạn ôn giãn cách. */
    public boolean reviewDue(Instant now) {
        return level == MasteryLevel.NEEDS_REVIEW
                || (level == MasteryLevel.MASTERED && nextReviewAt != null && !now.isBefore(nextReviewAt));
    }
}
