package vn.uom.learning;

import java.time.Instant;

/**
 * Chính sách cập nhật mức thành thạo sau mỗi câu trả lời đã chấm.
 * Bản mặc định dựa trên tỉ lệ đúng gần nhất + ôn giãn cách; thay bằng mô hình khác (BKT, IRT, Elo…)
 * bằng cách đăng ký một bean {@code @Primary} cài interface này.
 */
public interface MasteryPolicy {
    MasteryState next(MasteryState current, boolean correct, Instant at);
}
