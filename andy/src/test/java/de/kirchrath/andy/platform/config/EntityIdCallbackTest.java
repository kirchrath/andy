package de.kirchrath.andy.platform.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.platform.api.EntityWithId;
import de.kirchrath.andy.platform.api.UuidProvider;

class EntityIdCallbackTest {

    private final UuidProvider uuidProvider = mock(UuidProvider.class);
    private final EntityIdCallback callback = new EntityIdCallback(uuidProvider);

    @Test
    void thatConvertingAnEntityWithoutIdShouldResultIntoANewId() {
        // given
        var id = UUID.randomUUID();
        when(uuidProvider.randomUuid()).thenReturn(id);

        // when
        var converted = callback.onBeforeConvert(new Thing(null));

        // then
        assertThat(converted.id()).isEqualTo(id);
    }

    @Test
    void thatConvertingAnEntityWithIdShouldResultIntoTheSameEntity() {
        // given
        var thing = new Thing(UUID.randomUUID());

        // when
        var converted = callback.onBeforeConvert(thing);

        // then
        assertThat(converted).isSameAs(thing);
    }

    private record Thing(UUID id) implements EntityWithId<Thing> {

        @Override
        public Thing withId(UUID newId) {
            return new Thing(newId);
        }
    }
}
