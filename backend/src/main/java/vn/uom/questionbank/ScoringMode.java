package vn.uom.questionbank;

public enum ScoringMode {
    /** Đúng hết mới có điểm. */
    ALL_OR_NOTHING,
    /** Điểm theo tỉ lệ phần đúng. */
    PARTIAL;

    public static ScoringMode defaultFor(QuestionType type) {
        return switch (type) {
            case TRUE_FALSE, MATCHING, FILL_BLANK -> PARTIAL;
            default -> ALL_OR_NOTHING;
        };
    }
}
