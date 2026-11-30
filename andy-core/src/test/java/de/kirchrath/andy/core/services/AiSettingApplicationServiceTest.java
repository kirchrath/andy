package de.kirchrath.andy.core.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.dto.AiProviderTypeDto;
import de.kirchrath.andy.core.dto.AiSettingDataDto;
import de.kirchrath.andy.core.dto.AiSettingListDto;
import de.kirchrath.andy.core.dto.AiTestResultDto;
import de.kirchrath.andy.core.dto.LifeAreaDto;

class AiSettingApplicationServiceTest {

    private final AiSettingDomainService domainService = mock(AiSettingDomainService.class);
    private final AiSettingApplicationService service = new AiSettingApplicationService(domainService);

    @Test
    void thatEveryUseCaseShouldBeHandedOverToTheDomainService() {
        // given
        var list = new AiSettingListDto(List.of());
        var result = new AiTestResultDto(true, "OK");
        var data = new AiSettingDataDto(AiProviderTypeDto.OLLAMA, null, "m");
        when(domainService.findAiSettings()).thenReturn(list);
        when(domainService.testAiSetting(LifeAreaDto.WORK)).thenReturn(result);

        // when / then
        assertThat(service.findAiSettings()).isSameAs(list);
        assertThat(service.testAiSetting(LifeAreaDto.WORK)).isSameAs(result);
        service.saveAiSetting(LifeAreaDto.WORK, data);
        verify(domainService).saveAiSetting(LifeAreaDto.WORK, data);
    }
}
