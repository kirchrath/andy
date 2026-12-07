package de.kirchrath.andy.platform.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class TenantContextTest {

    private final TenantContext context = new TenantContext("andy");

    @Test
    void thatAskingWithoutContextShouldResultIntoNoTenantAndAnErrorForTheSchema() {
        // given / when / then
        assertThat(context.tenantId()).isEmpty();
        assertThatThrownBy(context::schema).isInstanceOf(NoTenantContextException.class);
    }

    @Test
    void thatAskingForTheCurrentTenantShouldResultIntoItsIdEmptyGloballyAndAnErrorWithoutContext() {
        // given
        var tenantId = UUID.randomUUID();

        // when / then
        assertThat(context.callInTenant(tenantId, context::current)).contains(tenantId);
        assertThat(context.callGlobal(context::current)).isEmpty();
        assertThatThrownBy(context::current).isInstanceOf(NoTenantContextException.class);
    }

    @Test
    void thatWorkingForATenantShouldResultIntoItsSchemaAndNoContextAfterwards() {
        // given
        var tenantId = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");

        // when
        var schema = context.callInTenant(tenantId, context::schema);

        // then
        assertThat(schema).isEqualTo("t_0f8fad5bd9cb469fa16570867728950e");
        assertThat(context.tenantId()).isEmpty();
    }

    @Test
    void thatWorkingGloballyInsideATenantShouldResultIntoTheGlobalSchemaAndTheTenantAgainAfterwards() {
        // given
        var tenantId = UUID.randomUUID();

        // when / then
        try (var ignored = context.enterTenant(tenantId)) {
            assertThat(context.callGlobal(context::schema)).isEqualTo("andy");
            context.runGlobal(() -> assertThat(context.tenantId()).isEmpty());
            assertThat(context.tenantId()).contains(tenantId);
        }
        assertThat(context.tenantId()).isEmpty();
        assertThat(context.globalSchema()).isEqualTo("andy");
    }
}
