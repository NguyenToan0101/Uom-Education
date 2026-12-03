package vn.uom.identity.internal;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PicturePasswordTest {

    @Test
    void orderMatters() {
        PicturePassword pw = PicturePassword.of(List.of("MEO", "CHO"));
        assertThat(pw.matches(PicturePassword.of(List.of("MEO", "CHO")))).isTrue();
        assertThat(pw.matches(PicturePassword.of(List.of("CHO", "MEO")))).isFalse();
    }

    @Test
    void encodeDecodeRoundTrip() {
        PicturePassword pw = PicturePassword.random(new SecureRandom());
        assertThat(PicturePassword.decode(pw.encode())).isEqualTo(pw);
    }

    @Test
    void rejectsSameAnimalTwiceAndUnknownAnimals() {
        assertThatThrownBy(() -> PicturePassword.of(List.of("MEO", "MEO"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PicturePassword.of(List.of("MEO", "RONG"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void classCodesAvoidAmbiguousCharacters() {
        SecureRandom rnd = new SecureRandom();
        for (int i = 0; i < 200; i++) {
            assertThat(Codes.newClassCode(rnd)).hasSize(6).doesNotContainPattern("[O0I1L]");
        }
        assertThat(Codes.normalizeClassCode(" um2a 26 ")).isEqualTo("UM2A26");
    }
}
