package de.kirchrath.andy.target.services;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.target.converter.TargetConverter;
import de.kirchrath.andy.target.converter.TargetMapper;
import de.kirchrath.andy.target.data.repository.TargetRepository;

class TargetDomainServiceTest {

    @Test
    void thatWorkingWithoutASignedInUserShouldResultIntoAnError() {
        // given
        var service = new TargetDomainService(mock(TargetRepository.class), new TargetConverter(mock(TargetMapper.class)),
                mock(TenantEncryption.class), host -> { }, new CurrentUser(), null, null, null, null, null, null, null, null, null, null);

        // when / then
        assertThatThrownBy(service::listTargets).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.getTarget(UUID.randomUUID())).isInstanceOf(IllegalStateException.class);
    }
}
