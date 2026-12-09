package de.kirchrath.andy.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.notification.outbound.NotificationDeliveryNotifier;
import de.kirchrath.andy.notification.services.NotificationRaisedEvent;
import de.kirchrath.andy.platform.api.NotificationDelivery;
import de.kirchrath.andy.platform.api.NotificationKind;

class NotificationDeliveryNotifierTest {

    @Test
    void thatADeliveryThatFailsShouldNotKeepTheOthersFromDelivering() {
        // given
        var failing = mock(NotificationDelivery.class);
        var working = mock(NotificationDelivery.class);
        doThrow(new IllegalStateException("down")).when(failing).deliver(any(), any(), any());
        var notifier = new NotificationDeliveryNotifier(List.of(failing, working));

        // when
        notifier.deliver(new NotificationRaisedEvent("anna", NotificationKind.SOURCE_RECONNECT, "Mail"));

        // then
        verify(working).deliver("anna", NotificationKind.SOURCE_RECONNECT, "Mail");
    }
}
