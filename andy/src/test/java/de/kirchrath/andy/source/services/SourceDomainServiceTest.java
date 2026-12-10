package de.kirchrath.andy.source.services;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.CurrentUser;
import de.kirchrath.andy.platform.api.TenantEncryption;
import de.kirchrath.andy.source.converter.SourceConverter;
import de.kirchrath.andy.source.converter.SourceMapper;
import de.kirchrath.andy.source.data.repository.SourceCursorRepository;
import de.kirchrath.andy.source.data.repository.SourceRepository;

class SourceDomainServiceTest {

    @Test
    void thatWorkingWithoutASignedInUserShouldResultIntoAnError() {
        // given
        var service = new SourceDomainService(mock(SourceRepository.class), mock(SourceCursorRepository.class),
                new SourceConverter(mock(SourceMapper.class)), mock(TenantEncryption.class), host -> { },
                new CurrentUser(), null, null, null, null, null, null, null, null, null);

        // when / then
        assertThatThrownBy(service::listSources).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.getSource(UUID.randomUUID())).isInstanceOf(IllegalStateException.class);
    }
}
