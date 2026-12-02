package de.kirchrath.andy.local;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabasePasswordTest {

    @TempDir
    Path directory;

    @Test
    void thatThePasswordShouldBeMadeUpOnceAndKeptInAFileOnlyTheUserCanRead() throws Exception {
        // given
        var file = directory.resolve("postgres.password");

        // when
        var first = DatabasePassword.load(file);
        var second = DatabasePassword.load(file);

        // then
        assertThat(first).hasSizeGreaterThan(30).isEqualTo(second);
        assertThat(Files.readString(file)).isEqualTo(first);
        assertThat(Files.getPosixFilePermissions(file))
                .isEqualTo(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
    }

    @Test
    void thatTheServerShouldBeAllowedToStartWithoutPasswordOnlyWhereItHasAConfigurationAlready() throws Exception {
        // given
        var hba = directory.resolve("pg_hba.conf");
        Files.writeString(hba, "host all all 127.0.0.1/32 scram-sha-256");

        // when
        DatabasePassword.allowStart(directory);
        var empty = Files.createDirectory(directory.resolve("new"));
        DatabasePassword.allowStart(empty);

        // then
        assertThat(Files.readString(hba)).contains("127.0.0.1/32 trust").doesNotContain("scram");
        assertThat(empty.resolve("pg_hba.conf")).doesNotExist();
    }

    @Test
    void thatSecuringShouldSetTheEscapedPasswordRequireItAndReloadTheServer() throws Exception {
        // given
        var connection = mock(Connection.class);
        var statement = mock(Statement.class);
        when(connection.createStatement()).thenReturn(statement);

        // when
        DatabasePassword.secure(connection, directory, "pw'x");

        // then
        verify(statement).execute("ALTER USER postgres PASSWORD 'pw''x'");
        verify(statement).execute("SELECT pg_reload_conf()");
        assertThat(Files.readString(directory.resolve("pg_hba.conf"))).contains("127.0.0.1/32 scram-sha-256");
    }
}
