package de.kirchrath.andy.platform.secrets;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SecretStoreTest {

    @Test
    void givenSecrets_whenListingNames_thenOnlyTheSortedNamesAreReturned() {
        // given
        var store = new SecretStore();
        store.put("b", "2");
        store.put("a", "1");

        // when / then
        assertThat(store.names()).containsExactly("a", "b");
        assertThat(store.get("a")).contains("1");
        assertThat(store.get("x")).isEmpty();
    }

    @Test
    void givenASecret_whenRemoving_thenItIsGoneAndASecondRemoveSaysSo() {
        // given
        var store = new SecretStore();
        store.put("a", "1");

        // when / then
        assertThat(store.remove("a")).isTrue();
        assertThat(store.remove("a")).isFalse();
    }
}
