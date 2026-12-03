package vn.uom.notification;

/**
 * @param type mã loại (HOMEWORK_ASSIGNED, HOMEWORK_DUE_SOON, BADGE_AWARDED, WEEKLY_REPORT…) để client chọn biểu tượng
 * @param link đường dẫn tương đối trong ứng dụng, có thể null
 */
public record NotificationMessage(String type, String title, String body, String link) {}
