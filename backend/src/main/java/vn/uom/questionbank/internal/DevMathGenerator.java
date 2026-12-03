package vn.uom.questionbank.internal;

import vn.uom.questionbank.CognitiveLevel;
import vn.uom.questionbank.QuestionBody;
import vn.uom.questionbank.QuestionBody.Choice;
import vn.uom.questionbank.QuestionBody.Statement;

import java.util.*;

/**
 * Sinh câu hỏi Toán 2 MẪU theo từng kỹ năng và mức độ cho môi trường dev (để Toán thích ứng có đủ câu luyện).
 * Dữ liệu thật do giáo viên soạn / nhập / AI gợi ý rồi duyệt.
 */
final class DevMathGenerator {
    record Gen(QuestionBody body, CognitiveLevel level, String explanation) {}

    private static final String[] NAMES = {"Lan", "Minh", "Hoa", "Nam", "Mai", "Tuấn", "Linh", "Bảo"};
    private static final String[] THINGS = {"quả cam", "cái kẹo", "bông hoa", "quyển vở", "viên bi", "con tem"};

    private final Random r;

    DevMathGenerator(long seed) {
        this.r = new Random(seed);
    }

    private int between(int lo, int hi) {
        return lo + r.nextInt(hi - lo + 1);
    }

    private QuestionBody.SingleChoice choice(String stem, int answer, int... distractors) {
        List<Integer> values = new ArrayList<>();
        values.add(answer);
        for (int d : distractors) if (!values.contains(d) && d >= 0) values.add(d);
        while (values.size() < 3) {
            int d = answer + between(-3, 3);
            if (d >= 0 && !values.contains(d)) values.add(d);
        }
        Collections.shuffle(values, r);
        List<Choice> opts = new ArrayList<>();
        String correct = null;
        for (int i = 0; i < values.size(); i++) {
            String id = String.valueOf((char) ('a' + i));
            opts.add(new Choice(id, String.valueOf(values.get(i)), null));
            if (values.get(i) == answer) correct = id;
        }
        return new QuestionBody.SingleChoice(stem, List.of(), opts, correct);
    }

    private static QuestionBody.FillBlank blank(String stem, int answer) {
        return new QuestionBody.FillBlank(stem, List.of(), Map.of("b1", List.of(String.valueOf(answer))), null);
    }

    List<Gen> numbersTo100(int n) {
        List<Gen> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int a = between(11, 98);
            switch (i % 4) {
                case 0 -> out.add(new Gen(blank("Số liền sau của " + a + " là {{b1}}", a + 1), CognitiveLevel.M1, a + " + 1 = " + (a + 1)));
                case 1 -> out.add(new Gen(blank("Số gồm " + a / 10 + " chục và " + a % 10 + " đơn vị là {{b1}}", a), CognitiveLevel.M1,
                        a / 10 + " chục và " + a % 10 + " đơn vị là " + a));
                case 2 -> {
                    int b = between(11, 98);
                    while (b == a) b = between(11, 98);
                    out.add(new Gen(choice("Số nào lớn hơn: " + a + " hay " + b + "?", Math.max(a, b), Math.min(a, b)),
                            CognitiveLevel.M2, "So sánh chữ số hàng chục trước, rồi đến hàng đơn vị."));
                }
                default -> {
                    Set<Integer> set = new LinkedHashSet<>();
                    while (set.size() < 4) set.add(between(10, 99));
                    List<Integer> nums = new ArrayList<>(set);
                    List<Choice> items = new ArrayList<>();
                    for (int k = 0; k < nums.size(); k++) items.add(new Choice("n" + k, String.valueOf(nums.get(k)), null));
                    List<String> order = items.stream().sorted(Comparator.comparingInt(c -> Integer.parseInt(c.text())))
                            .map(Choice::id).toList();
                    out.add(new Gen(new QuestionBody.Ordering("Sắp xếp các số theo thứ tự từ bé đến lớn:", List.of(), items, order),
                            CognitiveLevel.M2, null));
                }
            }
        }
        return out;
    }

    List<Gen> addSubWithin20(int n) {
        List<Gen> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int a = between(5, 9), b = between(11 - a, 9);
            int sum = a + b;
            switch (i % 5) {
                case 0 -> out.add(new Gen(blank(a + " + " + b + " = {{b1}}", sum), CognitiveLevel.M1,
                        a + " + " + (10 - a) + " = 10, 10 + " + (sum - 10) + " = " + sum));
                case 1 -> out.add(new Gen(blank(sum + " − " + a + " = {{b1}}", b), CognitiveLevel.M1, sum + " − " + a + " = " + b));
                case 2 -> out.add(new Gen(blank(a + " + {{b1}} = " + sum, b), CognitiveLevel.M2,
                        "Số cần tìm = " + sum + " − " + a + " = " + b));
                case 3 -> out.add(new Gen(new QuestionBody.TrueFalse("Đúng ghi Đ, sai ghi S:", List.of(), List.of(
                        new Statement("s1", a + " + " + b + " = " + sum, true),
                        new Statement("s2", sum + " − " + b + " = " + (a + 1), false))), CognitiveLevel.M2,
                        sum + " − " + b + " = " + a));
                default -> {
                    String name = NAMES[r.nextInt(NAMES.length)], thing = THINGS[r.nextInt(THINGS.length)];
                    out.add(new Gen(choice(name + " có " + sum + " " + thing + ", " + name + " cho bạn " + a + " " + thing
                            + ". Hỏi " + name + " còn lại bao nhiêu " + thing + "?", b, sum + a, b + 1),
                            CognitiveLevel.M3, sum + " − " + a + " = " + b + " (" + thing + ")"));
                }
            }
        }
        return out;
    }

    List<Gen> addSubWithin100(int n) {
        List<Gen> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int a = between(15, 59), b = between(12, 39);
            if ((a % 10) + (b % 10) < 10) b += 10 - (b % 10) - (a % 10) + between(0, 3);
            if (a + b > 99) b = 99 - a;
            int sum = a + b;
            switch (i % 4) {
                case 0 -> out.add(new Gen(blank(a + " + " + b + " = {{b1}}", sum), CognitiveLevel.M1, "Cộng có nhớ: " + a + " + " + b + " = " + sum));
                case 1 -> out.add(new Gen(blank(sum + " − " + b + " = {{b1}}", a), CognitiveLevel.M1, sum + " − " + b + " = " + a));
                case 2 -> out.add(new Gen(choice("Kết quả của " + sum + " − " + a + " là:", b, b + 10, b - 10),
                        CognitiveLevel.M2, "Nhớ 1 sang hàng chục khi trừ có nhớ."));
                default -> out.add(new Gen(blank("{{b1}} − " + b + " = " + a, sum), CognitiveLevel.M3,
                        "Số bị trừ = hiệu + số trừ = " + a + " + " + b + " = " + sum));
            }
        }
        return out;
    }

    List<Gen> wordProblems(int n) {
        List<Gen> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String name = NAMES[r.nextInt(NAMES.length)], other = NAMES[(r.nextInt(NAMES.length - 1) + 1) % NAMES.length];
            String thing = THINGS[r.nextInt(THINGS.length)];
            int a = between(12, 45), b = between(5, 25);
            switch (i % 3) {
                case 0 -> out.add(new Gen(choice(name + " có " + a + " " + thing + ", mẹ cho thêm " + b + " " + thing
                        + ". Hỏi " + name + " có tất cả bao nhiêu " + thing + "?", a + b, a - b, a + b + 10),
                        CognitiveLevel.M2, a + " + " + b + " = " + (a + b) + " (" + thing + ")"));
                case 1 -> out.add(new Gen(blank(name + " có " + a + " " + thing + ". " + other + " có nhiều hơn " + name + " "
                        + b + " " + thing + ". " + other + " có {{b1}} " + thing + ".", a + b), CognitiveLevel.M3,
                        "Nhiều hơn thì làm phép cộng: " + a + " + " + b + " = " + (a + b)));
                default -> out.add(new Gen(blank("Lớp em có " + (a + b) + " bạn, trong đó có " + a
                        + " bạn nam. Lớp em có {{b1}} bạn nữ.", b), CognitiveLevel.M2, (a + b) + " − " + a + " = " + b));
            }
        }
        return out;
    }

    List<Gen> measures(int n) {
        List<Gen> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int a = between(2, 30), b = between(1, 20);
            switch (i % 3) {
                case 0 -> out.add(new Gen(blank(a + " kg + " + b + " kg = {{b1}} kg", a + b), CognitiveLevel.M1, null));
                case 1 -> out.add(new Gen(blank((a + b) + " l − " + b + " l = {{b1}} l", a), CognitiveLevel.M1, null));
                default -> out.add(new Gen(choice("Bao gạo nặng " + (a + b) + " kg, mẹ đã dùng " + b
                        + " kg. Bao gạo còn lại bao nhiêu ki-lô-gam?", a, a + b + b, a + 1), CognitiveLevel.M2,
                        (a + b) + " − " + b + " = " + a + " (kg)"));
            }
        }
        return out;
    }
}
