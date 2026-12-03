package vn.uom.learning;

public enum MasteryLevel {
    NOT_STARTED,
    LEARNING,
    /** Đã từng thành thạo nhưng kết quả gần đây giảm hoặc trả lời sai khi ôn → cần ôn. */
    NEEDS_REVIEW,
    MASTERED
}
