package vn.uom.adaptivemath;

import vn.uom.learning.MasteryState;
import vn.uom.questionbank.CognitiveLevel;

/**
 * Chọn mức độ (M1/M2/M3) cho câu tiếp theo. Thay thuật toán (Elo, IRT, bandit…) bằng cách đăng ký một bean
 * {@code @Primary} cài interface này – phần còn lại của phân hệ không đổi.
 */
public interface DifficultySelector {

    /**
     * @param mastery        trạng thái thành thạo hiện tại của học sinh với kỹ năng (từ learning_event)
     * @param current        mức của câu vừa làm (null nếu là câu đầu phiên)
     * @param correctStreak  số câu đúng liên tiếp trong phiên
     * @param wrongStreak    số câu sai liên tiếp trong phiên
     */
    CognitiveLevel next(MasteryState mastery, CognitiveLevel current, int correctStreak, int wrongStreak);
}
