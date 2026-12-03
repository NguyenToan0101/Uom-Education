package vn.uom.wellbeing;

import java.util.UUID;

/** Giới hạn thời gian dùng mỗi ngày (phụ huynh đặt). Phân hệ học tập gọi trước khi bắt đầu một hoạt động mới. */
public interface ScreenTime {

    /**
     * @param limitMinutes     null = không giới hạn
     * @param remainingMinutes null = không giới hạn
     */
    record UsageToday(int usedMinutes, Integer limitMinutes, Integer remainingMinutes, boolean locked) {}

    UsageToday today(UUID studentId);

    /** Ném ApiException 403 SCREEN_TIME_EXCEEDED nếu hôm nay đã dùng hết thời gian cho phép. */
    void requireTimeLeft(UUID studentId);
}
