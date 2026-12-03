package vn.uom.learning;

/**
 * CỔNG DUY NHẤT để ghi kết quả học tập. Mọi phân hệ bắt buộc dùng service này – không phân hệ nào tự lưu
 * kết quả riêng cho mục đích báo cáo.
 */
public interface LearningEventService {

    /**
     * Kiểm tra, ghi sự kiện, cập nhật tiến độ kỹ năng và phát {@link LearningEventRecorded}.
     * Gửi lại cùng {@code idempotencyKey} trả về id đã có, không ghi trùng.
     *
     * @return id của learning_event
     */
    long record(RecordLearningEvent command);
}
