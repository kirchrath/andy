package de.kirchrath.andy.core.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;

class ElementTagApplicationServiceTest {

    private final ElementTagDomainService elementTagDomainService = mock(ElementTagDomainService.class);
    private final ElementTagApplicationService elementTagApplicationService =
            new ElementTagApplicationService(elementTagDomainService);

    @Test
    void thatLearningTagsShouldResultIntoDelegatingToTheDomainService() {
        // when
        elementTagApplicationService.learn("PERSONAL", List.of("home"));

        // then
        verify(elementTagDomainService).learn("PERSONAL", List.of("home"));
    }
}
