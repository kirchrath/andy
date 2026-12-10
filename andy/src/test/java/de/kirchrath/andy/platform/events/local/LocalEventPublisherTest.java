package de.kirchrath.andy.platform.events.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.NoTenantContextException;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.platform.events.TestEvent;
import tools.jackson.databind.json.JsonMapper;

class LocalEventPublisherTest {

    private final LocalEventLog log = mock(LocalEventLog.class);
    private final TenantContext context = new TenantContext("andy");
    private final AtomicInteger woken = new AtomicInteger();
    private final CurrentUser currentUser = new CurrentUser();
    private final LocalEventPublisher publisher =
            new LocalEventPublisher(log, JsonMapper.builder().build(), woken::incrementAndGet, context, currentUser);

    @Test
    void thatPublishingAnEventOfATenantShouldResultIntoItsJsonTenantAndUserInTheLogAndTheHandlersWoken() {
        // given
        var key = UUID.randomUUID();
        var tenantId = UUID.randomUUID();
        currentUser.setEventUser("owner-sub");

        // when
        try (var ignored = context.enterTenant(tenantId)) {
            publisher.publish("andy_task_task", key, new TestEvent("one"));
        } finally {
            currentUser.clearEventUser();
        }

        // then
        verify(log).append("andy_task_task", key, tenantId, "owner-sub", "{\"name\":\"one\"}");
        assertThat(woken).hasValue(1);
    }

    @Test
    void thatPublishingFromTheGlobalContextShouldResultIntoAnEventWithoutTenant() {
        // given
        var key = UUID.randomUUID();

        // when
        context.runGlobal(() -> publisher.publish("andy_tenant_status", key, new TestEvent("global")));

        // then
        verify(log).append("andy_tenant_status", key, null, null, "{\"name\":\"global\"}");
    }

    @Test
    void thatPublishingWithoutContextShouldResultIntoAnErrorAndNothingInTheLog() {
        // when / then
        assertThatThrownBy(() -> publisher.publish("andy_task_task", UUID.randomUUID(), new TestEvent("lost")))
                .isInstanceOf(NoTenantContextException.class);
        verify(log, never()).append(any(), any(), any(), any(), any());
        assertThat(woken).hasValue(0);
    }
}
