package vn.uom.identity.internal;

/**
 * Chống dò mật khẩu: khóa tài khoản sau N lần sai liên tiếp và giới hạn tần suất theo IP.
 * Bản Redis dùng khi chạy nhiều instance; bản memory chỉ cho test / một instance.
 */
interface LoginAttemptGuard {

    /** Ném ApiException 423 nếu tài khoản đang bị khóa. */
    void ensureNotLocked(String accountKey);

    /** @return số lần thử còn lại trước khi bị khóa (0 = vừa bị khóa). */
    int recordFailure(String accountKey);

    void reset(String accountKey);

    /** Ném ApiException 429 nếu vượt {@code maxPerMinute} yêu cầu trong phút hiện tại. */
    void checkRate(String bucket, int maxPerMinute);
}
