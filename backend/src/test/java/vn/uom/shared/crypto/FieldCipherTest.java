package vn.uom.shared.crypto;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FieldCipherTest {
    static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void roundTripWithRandomIv() {
        FieldCipher c = new FieldCipher(KEY);
        String a = c.encrypt("Nguyễn Minh An");
        assertThat(a).startsWith("v1:").isNotEqualTo(c.encrypt("Nguyễn Minh An"));
        assertThat(c.decrypt(a)).isEqualTo("Nguyễn Minh An");
    }

    @Test
    void wrongKeyFails() {
        String enc = new FieldCipher(KEY).encrypt("x");
        byte[] other = new byte[32];
        other[0] = 1;
        assertThatThrownBy(() -> new FieldCipher(Base64.getEncoder().encodeToString(other)).decrypt(enc))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsShortKey() {
        assertThatThrownBy(() -> new FieldCipher(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class);
    }
}
