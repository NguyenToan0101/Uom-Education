package vn.uom.questionbank;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Kết quả chấm một câu.
 * @param correct     null khi cần giáo viên chấm (tự luận)
 * @param score       null khi cần giáo viên chấm
 * @param partResults kết quả từng phần (từng nhận định / cặp nối / chỗ trống) để hiển thị phản hồi
 */
public record GradeResult(Boolean correct, BigDecimal score, BigDecimal maxScore, boolean needsManualGrading,
                          Map<String, Boolean> partResults) {

    public static GradeResult manual(BigDecimal maxScore) {
        return new GradeResult(null, null, maxScore, true, Map.of());
    }
}
