package vn.uom.identity.internal;

import java.security.SecureRandom;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Mật khẩu hình ảnh của học sinh: 2 con vật KHÁC NHAU, ĐÚNG THỨ TỰ, chọn từ {@link Animal} (12 hình → 132 tổ hợp).
 * Không gian nhỏ nên an toàn dựa vào giới hạn số lần thử (LoginAttemptGuard), không dựa vào băm.
 */
record PicturePassword(Animal first, Animal second) {

    enum Animal {
        MEO("Mèo"), CHO("Chó"), GA("Gà"), VIT("Vịt"), THO("Thỏ"), CA("Cá"),
        VOI("Voi"), KHI("Khỉ"), HUOU("Hươu cao cổ"), GAU("Gấu"), CHIM("Chim"), RUA("Rùa");

        final String label;

        Animal(String label) { this.label = label; }
    }

    PicturePassword {
        if (first == null || second == null) throw new IllegalArgumentException("Cần chọn đủ 2 hình");
        if (first == second) throw new IllegalArgumentException("Hai hình phải khác nhau");
    }

    static PicturePassword of(List<String> animals) {
        if (animals == null || animals.size() != 2) throw new IllegalArgumentException("Cần chọn đúng 2 hình");
        return new PicturePassword(Animal.valueOf(animals.get(0)), Animal.valueOf(animals.get(1)));
    }

    static PicturePassword random(SecureRandom rnd) {
        Animal[] all = Animal.values();
        Animal a = all[rnd.nextInt(all.length)];
        Animal b;
        do { b = all[rnd.nextInt(all.length)]; } while (b == a);
        return new PicturePassword(a, b);
    }

    String encode() { return first.name() + ">" + second.name(); }

    static PicturePassword decode(String s) {
        String[] parts = s.split(">");
        return new PicturePassword(Animal.valueOf(parts[0]), Animal.valueOf(parts[1]));
    }

    /** So sánh thời gian hằng để không lộ thông tin qua thời gian phản hồi. */
    boolean matches(PicturePassword other) {
        return MessageDigest.isEqual(encode().getBytes(StandardCharsets.US_ASCII),
                other.encode().getBytes(StandardCharsets.US_ASCII));
    }

    List<String> names() { return List.of(first.name(), second.name()); }
}
