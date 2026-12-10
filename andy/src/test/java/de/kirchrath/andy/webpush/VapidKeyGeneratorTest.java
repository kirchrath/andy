package de.kirchrath.andy.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.webpush.outbound.VapidKeyGenerator;

class VapidKeyGeneratorTest {

    private final VapidKeyGenerator generator = new VapidKeyGenerator();

    @Test
    void thatAPairShouldHaveTheFormBrowsersExpectAndDifferEveryTime() {
        // when
        var first = generator.generate();
        var second = generator.generate();

        // then
        var point = Base64.getUrlDecoder().decode(first.publicKey());
        assertThat(point).hasSize(65);
        assertThat(point[0]).isEqualTo((byte) 0x04);
        assertThat(Base64.getUrlDecoder().decode(first.privateKey())).hasSize(32);
        assertThat(first.publicKey()).doesNotContain("=", "+", "/").isNotEqualTo(second.publicKey());
    }

    @Test
    void thatShortCoordinatesShouldBePaddedToTheirFullLength() {
        // when
        var pairs = java.util.stream.IntStream.range(0, 300).mapToObj(i -> generator.generate()).toList();

        // then
        assertThat(pairs).allSatisfy(pair -> {
            assertThat(Base64.getUrlDecoder().decode(pair.publicKey())).hasSize(65);
            assertThat(Base64.getUrlDecoder().decode(pair.privateKey())).hasSize(32);
        });
    }

    @Test
    void thatAnUnknownAlgorithmShouldResultIntoAnException() {
        // when / then
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new VapidKeyGenerator("none").generate())
                .isInstanceOf(IllegalStateException.class);
    }
}
