package vn.uom.questionbank;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nội dung + đáp án của câu hỏi, lưu trong cột jsonb {@code question.body}.
 * Mọi loại câu đều có {@code stem} (đề) và {@code mediaIds} (ảnh/âm thanh trên MinIO) – câu có hình/âm thanh
 * không phải là loại riêng.
 * <p>
 * {@link #forStudent(Random)} trả về bản ĐÃ BỎ ĐÁP ÁN (và xáo trộn những gì lộ đáp án nếu giữ nguyên thứ tự)
 * – chỉ bản này được gửi tới trình duyệt của học sinh.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = QuestionBody.SingleChoice.class, name = "SINGLE_CHOICE"),
        @JsonSubTypes.Type(value = QuestionBody.MultipleChoice.class, name = "MULTIPLE_CHOICE"),
        @JsonSubTypes.Type(value = QuestionBody.TrueFalse.class, name = "TRUE_FALSE"),
        @JsonSubTypes.Type(value = QuestionBody.Matching.class, name = "MATCHING"),
        @JsonSubTypes.Type(value = QuestionBody.Ordering.class, name = "ORDERING"),
        @JsonSubTypes.Type(value = QuestionBody.FillBlank.class, name = "FILL_BLANK"),
        @JsonSubTypes.Type(value = QuestionBody.ShortAnswer.class, name = "SHORT_ANSWER"),
        @JsonSubTypes.Type(value = QuestionBody.Essay.class, name = "ESSAY"),
})
@JsonInclude(JsonInclude.Include.NON_NULL)
public sealed interface QuestionBody {

    String stem();

    List<String> mediaIds();

    QuestionType questionType();

    QuestionBody forStudent(Random rnd);

    /** @return danh sách lỗi cấu trúc (rỗng = hợp lệ). Thông điệp tiếng Việt cho giáo viên. */
    List<String> validate();

    record Choice(String id, String text, String mediaId) {}

    record Statement(String id, String text, Boolean answer) {}

    record RubricItem(String criterion, double points, String guidance) {}

    record SingleChoice(String stem, List<String> mediaIds, List<Choice> options, String correctOptionId)
            implements QuestionBody {
        public QuestionType questionType() { return QuestionType.SINGLE_CHOICE; }

        public QuestionBody forStudent(Random rnd) { return new SingleChoice(stem, mediaIds, options, null); }

        public List<String> validate() {
            List<String> p = new ArrayList<>(Checks.choices(options, 2));
            if (options != null && options.stream().noneMatch(o -> o.id().equals(correctOptionId))) {
                p.add("Đáp án đúng phải là một trong các phương án");
            }
            return p;
        }
    }

    record MultipleChoice(String stem, List<String> mediaIds, List<Choice> options, Set<String> correctOptionIds)
            implements QuestionBody {
        public QuestionType questionType() { return QuestionType.MULTIPLE_CHOICE; }

        public QuestionBody forStudent(Random rnd) { return new MultipleChoice(stem, mediaIds, options, null); }

        public List<String> validate() {
            List<String> p = new ArrayList<>(Checks.choices(options, 3));
            if (correctOptionIds == null || correctOptionIds.isEmpty()) p.add("Cần ít nhất 1 đáp án đúng");
            else if (options != null && !Checks.ids(options).containsAll(correctOptionIds)) p.add("Đáp án đúng không khớp phương án");
            return p;
        }
    }

    record TrueFalse(String stem, List<String> mediaIds, List<Statement> statements) implements QuestionBody {
        public QuestionType questionType() { return QuestionType.TRUE_FALSE; }

        public QuestionBody forStudent(Random rnd) {
            return new TrueFalse(stem, mediaIds, statements.stream().map(s -> new Statement(s.id(), s.text(), null)).toList());
        }

        public List<String> validate() {
            List<String> p = new ArrayList<>();
            if (statements == null || statements.isEmpty()) return List.of("Cần ít nhất 1 nhận định");
            if (statements.stream().anyMatch(s -> s.answer() == null)) p.add("Mỗi nhận định cần đáp án Đúng/Sai");
            if (statements.stream().map(Statement::id).distinct().count() != statements.size()) p.add("Mã nhận định bị trùng");
            return p;
        }
    }

    /** {@code pairs}: id cột trái → id cột phải. Cột phải được phép có phương án nhiễu. */
    record Matching(String stem, List<String> mediaIds, List<Choice> left, List<Choice> right, Map<String, String> pairs)
            implements QuestionBody {
        public QuestionType questionType() { return QuestionType.MATCHING; }

        public QuestionBody forStudent(Random rnd) {
            List<Choice> shuffled = new ArrayList<>(right);
            Collections.shuffle(shuffled, rnd);
            return new Matching(stem, mediaIds, left, shuffled, null);
        }

        public List<String> validate() {
            List<String> p = new ArrayList<>(Checks.choices(left, 2));
            p.addAll(Checks.choices(right, 2));
            if (p.isEmpty()) {
                if (pairs == null || !pairs.keySet().equals(Checks.ids(left))) p.add("Mỗi ô cột trái cần đúng một cặp nối");
                else if (!Checks.ids(right).containsAll(pairs.values())) p.add("Cặp nối trỏ tới ô không tồn tại");
                else if (new HashSet<>(pairs.values()).size() != pairs.size()) p.add("Hai ô cột trái không được nối cùng một ô");
            }
            return p;
        }
    }

    /** {@code items} lưu theo bất kỳ thứ tự nào; {@code correctOrder} là thứ tự id đúng. */
    record Ordering(String stem, List<String> mediaIds, List<Choice> items, List<String> correctOrder)
            implements QuestionBody {
        public QuestionType questionType() { return QuestionType.ORDERING; }

        public QuestionBody forStudent(Random rnd) {
            List<Choice> shuffled = new ArrayList<>(items);
            // Xáo đến khi khác thứ tự đúng (với ≥ 2 phần tử), tránh đề "tự giải".
            for (int i = 0; i < 10; i++) {
                Collections.shuffle(shuffled, rnd);
                if (!shuffled.stream().map(Choice::id).toList().equals(correctOrder)) break;
            }
            return new Ordering(stem, mediaIds, shuffled, null);
        }

        public List<String> validate() {
            List<String> p = new ArrayList<>(Checks.choices(items, 2));
            if (correctOrder == null || correctOrder.size() != (items == null ? 0 : items.size())
                    || !new HashSet<>(correctOrder).equals(Checks.ids(items))) {
                p.add("Thứ tự đúng phải chứa mỗi mục đúng một lần");
            }
            return p;
        }
    }

    /**
     * Đề chứa chỗ trống dạng {@code {{b1}}}. {@code blanks}: id chỗ trống → các đáp án chấp nhận.
     * So sánh: chuẩn hóa Unicode/khoảng trắng; số so theo giá trị (chấp nhận dấu phẩy thập phân).
     */
    record FillBlank(String stem, List<String> mediaIds, Map<String, List<String>> blanks, Boolean caseSensitive)
            implements QuestionBody {
        static final Pattern BLANK = Pattern.compile("\\{\\{(\\w+)}}");

        public QuestionType questionType() { return QuestionType.FILL_BLANK; }

        public QuestionBody forStudent(Random rnd) {
            Map<String, List<String>> empty = new LinkedHashMap<>();
            blankIds(stem).forEach(id -> empty.put(id, List.of()));
            return new FillBlank(stem, mediaIds, empty, null);
        }

        public List<String> validate() {
            List<String> p = new ArrayList<>();
            Set<String> inStem = new LinkedHashSet<>(blankIds(stem));
            if (inStem.isEmpty()) p.add("Đề cần ít nhất một chỗ trống dạng {{b1}}");
            if (blanks == null || !blanks.keySet().equals(inStem)) p.add("Chỗ trống trong đề và đáp án không khớp");
            else if (blanks.values().stream().anyMatch(v -> v == null || v.isEmpty() || v.stream().allMatch(String::isBlank))) {
                p.add("Mỗi chỗ trống cần ít nhất một đáp án");
            }
            return p;
        }

        static List<String> blankIds(String stem) {
            List<String> ids = new ArrayList<>();
            if (stem == null) return ids;
            Matcher m = BLANK.matcher(stem);
            while (m.find()) ids.add(m.group(1));
            return ids;
        }
    }

    record ShortAnswer(String stem, List<String> mediaIds, String sampleAnswer, List<RubricItem> rubric)
            implements QuestionBody {
        public QuestionType questionType() { return QuestionType.SHORT_ANSWER; }

        public QuestionBody forStudent(Random rnd) { return new ShortAnswer(stem, mediaIds, null, null); }

        public List<String> validate() { return Checks.open(stem, rubric); }
    }

    /** Tự luận / tập làm văn: AI gợi ý điểm theo rubric, giáo viên chốt. */
    record Essay(String stem, List<String> mediaIds, String sampleAnswer, List<RubricItem> rubric)
            implements QuestionBody {
        public QuestionType questionType() { return QuestionType.ESSAY; }

        public QuestionBody forStudent(Random rnd) { return new Essay(stem, mediaIds, null, null); }

        public List<String> validate() { return Checks.open(stem, rubric); }
    }

    final class Checks {
        private Checks() {}

        static Set<String> ids(List<Choice> cs) {
            Set<String> s = new HashSet<>();
            if (cs != null) cs.forEach(c -> s.add(c.id()));
            return s;
        }

        static List<String> choices(List<Choice> cs, int min) {
            List<String> p = new ArrayList<>();
            if (cs == null || cs.size() < min) {
                p.add("Cần ít nhất " + min + " phương án");
                return p;
            }
            if (ids(cs).size() != cs.size()) p.add("Mã phương án bị trùng");
            if (cs.stream().anyMatch(c -> (c.text() == null || c.text().isBlank()) && c.mediaId() == null)) {
                p.add("Phương án không được để trống");
            }
            long distinctTexts = cs.stream().map(c -> c.text() == null ? c.mediaId() : c.text().trim().toLowerCase()).distinct().count();
            if (distinctTexts != cs.size()) p.add("Có hai phương án giống nhau");
            return p;
        }

        static List<String> open(String stem, List<RubricItem> rubric) {
            List<String> p = new ArrayList<>();
            if (stem == null || stem.isBlank()) p.add("Đề không được để trống");
            if (rubric == null || rubric.isEmpty()) p.add("Cần hướng dẫn chấm (tiêu chí và điểm)");
            return p;
        }
    }
}
