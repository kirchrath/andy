package de.kirchrath.andy.notification;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import de.kirchrath.andy.notification.converter.NotificationMapper;
import de.kirchrath.andy.notification.data.repository.NotificationRepository;
import de.kirchrath.andy.notification.services.NotificationDomainService;
import de.kirchrath.andy.platform.api.CurrentUser;

class NotificationDomainServiceTest {

    @Test
    void thatListingWithoutASignedInUserShouldResultIntoAnError() {
        // given
        var service = new NotificationDomainService(mock(NotificationRepository.class), mock(NotificationMapper.class),
                new CurrentUser(), mock(ApplicationEventPublisher.class));

        // when / then
        assertThatThrownBy(service::list).isInstanceOf(IllegalStateException.class);
    }
}
