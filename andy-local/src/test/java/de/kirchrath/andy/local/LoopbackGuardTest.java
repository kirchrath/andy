package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LoopbackGuardTest {

    @Test
    void thatLoopbackHostsWithoutOriginShouldBeAllowed() {
        // when / then
        assertThat(LoopbackGuard.allows("localhost", null)).isTrue();
        assertThat(LoopbackGuard.allows("127.0.0.1", null)).isTrue();
        assertThat(LoopbackGuard.allows("[::1]", null)).isTrue();
        assertThat(LoopbackGuard.allows("LOCALHOST", null)).isTrue();
    }

    @Test
    void thatAForeignOrNoHostShouldBeRejected() {
        // when / then
        assertThat(LoopbackGuard.allows("evil.example", null)).isFalse();
        assertThat(LoopbackGuard.allows(null, null)).isFalse();
    }

    @Test
    void thatOnlyLoopbackHttpOriginsShouldBeAllowed() {
        // when / then
        assertThat(LoopbackGuard.allows("localhost", "http://localhost:5173")).isTrue();
        assertThat(LoopbackGuard.allows("localhost", "https://127.0.0.1")).isTrue();
        assertThat(LoopbackGuard.allows("localhost", "https://evil.example")).isFalse();
        assertThat(LoopbackGuard.allows("localhost", "file://localhost/x")).isFalse();
        assertThat(LoopbackGuard.allows("localhost", "http://[bad")).isFalse();
        assertThat(LoopbackGuard.allows("localhost", "http:///x")).isFalse();
    }
}
