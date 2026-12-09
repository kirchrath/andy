package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

class ServicePortsTest {

    @Test
    void thatAKnownServiceShouldHaveItsPortAndAnUnknownOneNone() {
        // given
        var ports = new ServicePorts(Map.of("task", 1234));

        // when / then
        assertThat(ports.of("task")).isEqualTo(1234);
        assertThat(ports.of("nope")).isNull();
    }

    @Test
    void thatTheServiceOfAPathSegmentShouldBeAndyItselfOrTheNameAfterThePrefix() {
        // when / then
        assertThat(ServicePorts.service("andy")).isEqualTo("andy");
        assertThat(ServicePorts.service("andy-admin")).isEqualTo("admin");
        assertThat(ServicePorts.service("other")).isNull();
        assertThat(ServicePorts.service("")).isNull();
    }
}
