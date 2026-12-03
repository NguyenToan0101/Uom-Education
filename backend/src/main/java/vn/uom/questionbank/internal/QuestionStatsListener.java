package vn.uom.questionbank.internal;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import vn.uom.learning.LearningEventRecorded;

/**
 * Cập nhật thống kê thực tế của câu hỏi (số lần dùng, tỉ lệ đúng → độ khó thực tế) từ kết quả học tập chung.
 * Chạy bất đồng bộ sau commit, trong transaction riêng.
 */
@Component
class QuestionStatsListener {
    private final QuestionRepository repo;

    QuestionStatsListener(QuestionRepository repo) {
        this.repo = repo;
    }

    @ApplicationModuleListener
    void on(LearningEventRecorded e) {
        // Bỏ qua bản sửa điểm (không phải lượt trả lời mới) và câu chưa chấm đúng/sai.
        // Lưu ý: khi Modulith phát lại sự kiện chưa hoàn tất, thống kê có thể bị đếm 2 lần – chấp nhận được
        // vì đây là số liệu ước lượng độ khó, không phải điểm của học sinh.
        if (e.questionId() == null || e.isCorrect() == null || e.supersedesId() != null) return;
        repo.incrementUsage(e.questionId(), e.isCorrect());
    }
}
