package vn.uom.adaptivemath.internal;

import vn.uom.questionbank.CognitiveLevel;
import vn.uom.questionbank.QuestionView;

import java.util.*;

/** Chọn câu từ kho theo mức mong muốn, tránh lặp trong phiên. Hàm thuần để kiểm thử. */
final class QuestionPicker {
    private QuestionPicker() {}

    /** Khi kho đã ra hết: cho phép lặp lại nhưng không lặp {@value} câu gần nhất. */
    static final int NO_REPEAT_WINDOW = 3;

    static Optional<QuestionView> pick(List<QuestionView> pool, CognitiveLevel target, List<UUID> served, Random rnd) {
        if (pool.isEmpty()) return Optional.empty();
        Set<UUID> seen = new HashSet<>(served);
        List<QuestionView> fresh = pool.stream().filter(q -> !seen.contains(q.id())).toList();
        List<QuestionView> candidates = fresh;
        if (candidates.isEmpty()) {
            Set<UUID> recent = new HashSet<>(served.subList(Math.max(0, served.size() - NO_REPEAT_WINDOW), served.size()));
            candidates = pool.stream().filter(q -> !recent.contains(q.id())).toList();
            if (candidates.isEmpty()) candidates = pool;
        }
        // Gần mức mong muốn nhất trước (câu không gắn mức coi như M2).
        int best = candidates.stream().mapToInt(q -> distance(q.level(), target)).min().orElse(0);
        List<QuestionView> closest = candidates.stream().filter(q -> distance(q.level(), target) == best).toList();
        return Optional.of(closest.get(rnd.nextInt(closest.size())));
    }

    static int distance(CognitiveLevel level, CognitiveLevel target) {
        int a = level == null ? 1 : level.ordinal();
        return Math.abs(a - target.ordinal());
    }
}
