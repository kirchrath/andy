package de.kirchrath.andy.platform.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class CryptoPropertiesTest {

    @Test
    void thatAMasterKeyOf32BytesShouldResultIntoItsBytes() {
        // given
        var key = new byte[32];
        key[0] = 7;

        // when
        var properties = new CryptoProperties(" " + Base64.getEncoder().encodeToString(key) + "\n");

        // then
        assertThat(properties.masterKeyBytes()).isEqualTo(key);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "no base64!", "AAAA"})
    void thatAMissingOrInvalidMasterKeyShouldResultIntoAnError(String masterKey) {
        // given / when / then
        assertThatThrownBy(() -> new CryptoProperties(masterKey))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("app.crypto.master-key");
    }
}
