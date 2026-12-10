package de.kirchrath.andy.platform.crypto;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AesGcmTest {

    private final AesGcm aesGcm = new AesGcm();

    @Test
    void thatEncryptingWithAKeyOfAWrongSizeShouldResultIntoAnError() {
        // given
        var key = new byte[5];

        // when / then
        assertThatThrownBy(() -> aesGcm.encrypt(key, new byte[] {1}, new byte[0]))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Encryption failed");
    }
}
