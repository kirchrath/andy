package de.kirchrath.andy.platform.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import de.kirchrath.andy.platform.api.NoTenantContextException;
import de.kirchrath.andy.platform.api.TenantContext;

class TenantSchemaDataSourceTest {

    private final DataSource target = mock(DataSource.class);
    private final Connection connection = mock(Connection.class);
    private final Statement statement = mock(Statement.class);

    @Test
    void thatGettingAConnectionForATenantShouldResultIntoItsSchemaOnTheConnection() throws SQLException {
        // given
        var context = new TenantContext("andy");
        var tenantId = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");
        when(target.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);

        // when
        Connection result;
        try (var ignored = context.enterTenant(tenantId)) {
            result = new TenantSchemaDataSource(target, context).getConnection();
        }

        // then
        assertThat(result).isSameAs(connection);
        verify(statement).execute("SET search_path TO t_0f8fad5bd9cb469fa16570867728950e");
    }

    @Test
    void thatGettingAConnectionWithCredentialsGloballyShouldResultIntoTheGlobalSchema() throws SQLException {
        // given
        var context = new TenantContext("andy");
        when(target.getConnection("user", "secret")).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);

        // when
        context.runGlobal(() -> {
            try {
                new TenantSchemaDataSource(target, context).getConnection("user", "secret");
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        });

        // then
        verify(statement).execute("SET search_path TO andy");
    }

    @Test
    void thatGettingAConnectionWithoutContextShouldResultIntoAnErrorWithoutConnection() {
        // given
        var dataSource = new TenantSchemaDataSource(target, new TenantContext("andy"));

        // when / then
        assertThatThrownBy(dataSource::getConnection).isInstanceOf(NoTenantContextException.class);
        verifyNoInteractions(target);
    }

    @Test
    void thatAnInvalidGlobalSchemaShouldResultIntoAnError() {
        // given
        var context = new TenantContext("andy; DROP TABLE x");
        var dataSource = new TenantSchemaDataSource(target, context);

        // when / then
        context.runGlobal(() -> assertThatThrownBy(dataSource::getConnection).isInstanceOf(IllegalStateException.class));
    }

    @Test
    void thatAFailingSchemaChangeShouldResultIntoAClosedConnectionAndTheError() throws SQLException {
        // given
        var context = new TenantContext("andy");
        when(target.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.execute(anyString())).thenThrow(new SQLException("broken"));
        var dataSource = new TenantSchemaDataSource(target, context);

        // when / then
        context.runGlobal(() -> assertThatThrownBy(dataSource::getConnection).hasMessage("broken"));
        verify(connection).close();
    }

    @Test
    void thatPostProcessingShouldResultIntoWrappedDataSourcesOnly() {
        // given
        @SuppressWarnings("unchecked")
        ObjectProvider<TenantContext> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(new TenantContext("andy"));
        var processor = new TenantSchemaDataSourcePostProcessor(provider);

        // when
        var wrapped = processor.postProcessAfterInitialization(target, "dataSource");
        var again = processor.postProcessAfterInitialization(wrapped, "dataSource");
        var other = processor.postProcessAfterInitialization("other", "other");

        // then
        assertThat(wrapped).isInstanceOf(TenantSchemaDataSource.class);
        assertThat(again).isSameAs(wrapped);
        assertThat(other).isEqualTo("other");
    }
}
