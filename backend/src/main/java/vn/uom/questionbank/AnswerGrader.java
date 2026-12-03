package vn.uom.questionbank;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.*;

/**
 * Chấm tự động – hàm thuần, không truy cập DB, dùng chung cho Bài tập, Toán thích ứng, Kiểm tra định kỳ.
 * Câu trả lời sai loại hoặc thiếu được coi là sai (không ném lỗi) để một câu hỏng không làm hỏng cả bài.
 */
public final class AnswerGrader {
    private AnswerGrader() {}

    public static GradeResult grade(QuestionBody q, Answer a, BigDecimal maxScore) {
        return grade(q, a, maxScore, ScoringMode.defaultFor(q.questionType()));
    }

    public static GradeResult grade(QuestionBody q, Answer a, BigDecimal maxScore, ScoringMode mode) {
        Objects.requireNonNull(maxScore, "maxScore");
        return switch (q) {
            case QuestionBody.SingleChoice sc -> {
                boolean ok = a instanceof Answer.SingleChoiceAnswer s && sc.correctOptionId().equals(s.optionId());
                yield binary(ok, maxScore);
            }
            case QuestionBody.MultipleChoice mc -> {
                Set<String> chosen = a instanceof Answer.MultipleChoiceAnswer m && m.optionIds() != null ? m.optionIds() : Set.of();
                boolean exact = chosen.equals(mc.correctOptionIds());
                if (mode == ScoringMode.ALL_OR_NOTHING || exact) yield binary(exact, maxScore);
                // Điểm từng phần: (đúng đã chọn − sai đã chọn) / tổng đáp án đúng, không âm.
                long right = chosen.stream().filter(mc.correctOptionIds()::contains).count();
                long wrong = chosen.size() - right;
                yield partial(Math.max(0, right - wrong), mc.correctOptionIds().size(), maxScore, Map.of());
            }
            case QuestionBody.TrueFalse tf -> {
                Map<String, Boolean> given = a instanceof Answer.TrueFalseAnswer t && t.values() != null ? t.values() : Map.of();
                Map<String, Boolean> parts = new LinkedHashMap<>();
                tf.statements().forEach(s -> parts.put(s.id(), s.answer().equals(given.get(s.id()))));
                yield byParts(parts, maxScore, mode);
            }
            case QuestionBody.Matching m -> {
                Map<String, String> given = a instanceof Answer.MatchingAnswer ma && ma.pairs() != null ? ma.pairs() : Map.of();
                Map<String, Boolean> parts = new LinkedHashMap<>();
                m.pairs().forEach((l, r) -> parts.put(l, r.equals(given.get(l))));
                yield byParts(parts, maxScore, mode);
            }
            case QuestionBody.Ordering o -> {
                List<String> given = a instanceof Answer.OrderingAnswer oa && oa.order() != null ? oa.order() : List.of();
                if (mode == ScoringMode.ALL_OR_NOTHING) yield binary(o.correctOrder().equals(given), maxScore);
                Map<String, Boolean> parts = new LinkedHashMap<>();
                for (int i = 0; i < o.correctOrder().size(); i++) {
                    parts.put(o.correctOrder().get(i), i < given.size() && o.correctOrder().get(i).equals(given.get(i)));
                }
                yield byParts(parts, maxScore, mode);
            }
            case QuestionBody.FillBlank fb -> {
                Map<String, String> given = a instanceof Answer.FillBlankAnswer f && f.values() != null ? f.values() : Map.of();
                boolean cs = Boolean.TRUE.equals(fb.caseSensitive());
                Map<String, Boolean> parts = new LinkedHashMap<>();
                fb.blanks().forEach((id, accepted) -> parts.put(id, accepted.stream().anyMatch(x -> sameText(x, given.get(id), cs))));
                yield byParts(parts, maxScore, mode);
            }
            case QuestionBody.ShortAnswer ignored -> GradeResult.manual(maxScore);
            case QuestionBody.Essay ignored -> GradeResult.manual(maxScore);
        };
    }

    /** So khớp đáp án điền khuyết: chuẩn hóa NFC + khoảng trắng; nếu cả hai là số thì so theo giá trị. */
    static boolean sameText(String expected, String given, boolean caseSensitive) {
        if (given == null) return false;
        String e = normalize(expected), g = normalize(given);
        BigDecimal en = asNumber(e), gn = asNumber(g);
        if (en != null && gn != null) return en.compareTo(gn) == 0;
        return caseSensitive ? e.equals(g) : e.toLowerCase(Locale.ROOT).equals(g.toLowerCase(Locale.ROOT));
    }

    static String normalize(String s) {
        // Bàn phím tiếng Việt có thể sinh dạng tổ hợp (NFD) – đưa về NFC trước khi so.
        return Normalizer.normalize(s, Normalizer.Form.NFC).trim().replaceAll("\\s+", " ");
    }

    /** "12", "12,5", "12.5", "1 000" → số; ngược lại null. */
    static BigDecimal asNumber(String s) {
        String t = s.replace(" ", "");
        if (!t.matches("-?\\d+([.,]\\d+)?")) return null;
        return new BigDecimal(t.replace(',', '.'));
    }

    private static GradeResult binary(boolean ok, BigDecimal max) {
        return new GradeResult(ok, ok ? max.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2), max, false, Map.of());
    }

    private static GradeResult byParts(Map<String, Boolean> parts, BigDecimal max, ScoringMode mode) {
        long right = parts.values().stream().filter(b -> b).count();
        boolean all = right == parts.size() && !parts.isEmpty();
        if (mode == ScoringMode.ALL_OR_NOTHING) {
            GradeResult b = binary(all, max);
            return new GradeResult(b.correct(), b.score(), max, false, parts);
        }
        return partial(right, parts.size(), max, parts);
    }

    private static GradeResult partial(long right, long total, BigDecimal max, Map<String, Boolean> parts) {
        BigDecimal score = total == 0 ? BigDecimal.ZERO
                : max.multiply(BigDecimal.valueOf(right)).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
        return new GradeResult(right == total && total > 0, score.setScale(2, RoundingMode.HALF_UP), max, false, parts);
    }
}
