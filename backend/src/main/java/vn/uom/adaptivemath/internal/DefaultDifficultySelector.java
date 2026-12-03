package vn.uom.adaptivemath.internal;

import org.springframework.stereotype.Component;
import vn.uom.adaptivemath.DifficultySelector;
import vn.uom.learning.MasteryLevel;
import vn.uom.learning.MasteryState;
import vn.uom.questionbank.CognitiveLevel;

/**
 * Mặc định: câu đầu phiên theo tỉ lệ đúng gần đây; trong phiên, đúng 2 câu liên tiếp → lên mức, sai 1 câu → xuống mức
 * (trẻ nhỏ dễ nản nếu sai liên tục – ưu tiên giữ tỉ lệ thành công khoảng 70–85%).
 */
@Component
class DefaultDifficultySelector implements DifficultySelector {

    @Override
    public CognitiveLevel next(MasteryState m, CognitiveLevel current, int correctStreak, int wrongStreak) {
        if (current == null) return startLevel(m);
        if (wrongStreak >= 1) return down(current);
        if (correctStreak >= 2) return up(current);
        return current;
    }

    static CognitiveLevel startLevel(MasteryState m) {
        if (m == null || m.level() == MasteryLevel.NOT_STARTED || m.attempts() < 3) return CognitiveLevel.M1;
        if (m.level() == MasteryLevel.NEEDS_REVIEW) return CognitiveLevel.M1;
        String recent = m.recentResults();
        double acc = recent.isEmpty() ? 0 : (double) recent.chars().filter(c -> c == '1').count() / recent.length();
        if (m.level() == MasteryLevel.MASTERED || acc >= 0.85) return CognitiveLevel.M2;
        return acc >= 0.6 ? CognitiveLevel.M2 : CognitiveLevel.M1;
    }

    static CognitiveLevel up(CognitiveLevel l) {
        return l == CognitiveLevel.M1 ? CognitiveLevel.M2 : CognitiveLevel.M3;
    }

    static CognitiveLevel down(CognitiveLevel l) {
        return l == CognitiveLevel.M3 ? CognitiveLevel.M2 : CognitiveLevel.M1;
    }
}
