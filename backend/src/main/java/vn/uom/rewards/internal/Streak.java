package vn.uom.rewards.internal;

import java.time.LocalDate;

/**
 * Chuỗi ngày học liên tiếp – hàm thuần. Ngày tính theo giờ Việt Nam.
 * Một ngày có ít nhất một kết quả học tập = một ngày học.
 */
record Streak(LocalDate lastActiveDate, int current, int longest) {

    Streak recordActivity(LocalDate day) {
        if (lastActiveDate == null) return new Streak(day, 1, Math.max(longest, 1));
        if (!day.isAfter(lastActiveDate)) return this;   // cùng ngày hoặc sự kiện đến muộn
        int next = day.equals(lastActiveDate.plusDays(1)) ? current + 1 : 1;
        return new Streak(day, next, Math.max(longest, next));
    }

    /** Chuỗi hiển thị hôm nay: bị đứt nếu hôm qua và hôm nay đều chưa học. */
    int effectiveCurrent(LocalDate today) {
        if (lastActiveDate == null) return 0;
        return lastActiveDate.isBefore(today.minusDays(1)) ? 0 : current;
    }
}
