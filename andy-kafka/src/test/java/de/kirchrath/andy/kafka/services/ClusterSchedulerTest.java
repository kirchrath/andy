package de.kirchrath.andy.kafka.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

class ClusterSchedulerTest {

    @Test
    void thatPollingShouldResultIntoOnePollPerCluster() {
        // given
        var applicationService = mock(ClusterApplicationService.class);
        when(applicationService.findClusterNames()).thenReturn(List.of("home", "partner"));
        var scheduler = new ClusterScheduler(applicationService);

        // when
        scheduler.pollClusters();

        // then
        verify(applicationService).poll("home");
        verify(applicationService).poll("partner");
    }
}
