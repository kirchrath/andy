package de.kirchrath.andy.core.services;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.core.data.entity.LifeArea;

class ElementTagDomainServiceTest {

    private final ElementTags elementTags = mock(ElementTags.class);
    private final ElementTagDomainService elementTagDomainService = new ElementTagDomainService(elementTags);

    @Test
    void thatLearningTagsOfAnAreaShouldResultIntoTheTagsOfThatArea() {
        // when
        elementTagDomainService.learn("WORK", List.of("tax"));

        // then
        verify(elementTags).learn(LifeArea.WORK, List.of("tax"));
    }
}
