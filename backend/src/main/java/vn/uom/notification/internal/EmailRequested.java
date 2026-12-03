package vn.uom.notification.internal;

/** Sự kiện nội bộ: gửi email sau khi transaction commit (lưu bền, tự thử lại khi khởi động lại). */
record EmailRequested(String to, String subject, String body) {}
