package de.kirchrath.andy.webpush;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.webpush.data.entity.WebPushSubscription;
import de.kirchrath.andy.webpush.data.repository.WebPushSubscriptionRepository;
import de.kirchrath.andy.webpush.services.WebPushDomainService;

class WebPushDomainServiceTest {

    @Test
    void thatUnsubscribingWithoutASignedInUserShouldResultIntoAnException() {
        // given
        var subscriptions = mock(WebPushSubscriptionRepository.class);
        when(subscriptions.findByEndpoint("https://push.example/1"))
                .thenReturn(Optional.of(WebPushSubscription.builder().owner("someone").endpoint("https://push.example/1").build()));
        var currentUser = mock(CurrentUser.class);
        when(currentUser.id()).thenReturn(Optional.empty());
        var service = new WebPushDomainService(null, subscriptions, null, null, null, currentUser);

        // when / then
        assertThatThrownBy(() -> service.unsubscribe("https://push.example/1")).isInstanceOf(IllegalStateException.class);
    }
}
