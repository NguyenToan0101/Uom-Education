package vn.uom.identity.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Sinh mã lớp và token thẻ QR. */
final class Codes {
    /** Bỏ O/0/I/1/L để trẻ và giáo viên không đọc nhầm. */
    static final String CLASS_CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int CLASS_CODE_LENGTH = 6;

    private Codes() {}

    static String newClassCode(SecureRandom rnd) {
        StringBuilder sb = new StringBuilder(CLASS_CODE_LENGTH);
        for (int i = 0; i < CLASS_CODE_LENGTH; i++) {
            sb.append(CLASS_CODE_ALPHABET.charAt(rnd.nextInt(CLASS_CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    static String normalizeClassCode(String input) {
        return input == null ? "" : input.trim().toUpperCase().replace(" ", "");
    }

    /** 32 byte ngẫu nhiên, base64url – chỉ trả ra một lần khi in thẻ. */
    static String newQrToken(SecureRandom rnd) {
        byte[] b = new byte[32];
        rnd.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    /** Mật khẩu tạm cho phụ huynh mới: 10 ký tự dễ đọc. */
    static String newTemporaryPassword(SecureRandom rnd) {
        StringBuilder sb = new StringBuilder(10);
        for (int i = 0; i < 10; i++) sb.append(CLASS_CODE_ALPHABET.toLowerCase().charAt(rnd.nextInt(CLASS_CODE_ALPHABET.length())));
        return sb.toString();
    }

    static String sha256Hex(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
