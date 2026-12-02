package de.kirchrath.andy.local;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Set;

/**
 * The password of the embedded PostgreSQL. The server starts without a password (the library sets it up that way); right after the
 * start the user gets a random password and the server asks for it on every connection (scram), so other programs on this computer
 * cannot use the database while Andy runs. The password is made once and kept in a file of the data directory that only the user
 * can read.
 */
final class DatabasePassword {

    private static final int PASSWORD_BYTES = 32;
    private static final String USER = "postgres";
    private static final String HBA = "pg_hba.conf";
    private static final String TRUST = """
            # Written by Andy before the start of the server; secure() makes the server ask for the password right after it.
            local all all trust
            host all all 127.0.0.1/32 trust
            host all all ::1/128 trust
            """;
    private static final String SCRAM = """
            # Written by Andy: only local sockets of the user and connections with the password.
            local all all trust
            host all all 127.0.0.1/32 scram-sha-256
            host all all ::1/128 scram-sha-256
            """;

    private DatabasePassword() {
    }

    /** The password of the data directory; made up and kept in {@code file} on first use. */
    static String load(Path file) throws IOException {
        if (Files.exists(file)) {
            return Files.readString(file).strip();
        }
        var bytes = new byte[PASSWORD_BYTES];
        new SecureRandom().nextBytes(bytes);
        var password = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Files.createFile(file, PosixFilePermissions.asFileAttribute(Set.of(
                java.nio.file.attribute.PosixFilePermission.OWNER_READ,
                java.nio.file.attribute.PosixFilePermission.OWNER_WRITE)));
        Files.writeString(file, password);
        return password;
    }

    /** Lets the server of this data directory start without a password again, as the library needs it to start the server. */
    static void allowStart(Path dataDirectory) throws IOException {
        var hba = dataDirectory.resolve(HBA);
        if (Files.exists(hba)) {
            Files.writeString(hba, TRUST);
        }
    }

    /** Sets the password of the server that has just started and makes it ask for it from now on. */
    static void secure(Connection connection, Path dataDirectory, String password) throws IOException, SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute("ALTER USER " + USER + " PASSWORD '" + password.replace("'", "''") + "'");
            Files.writeString(dataDirectory.resolve(HBA), SCRAM);
            statement.execute("SELECT pg_reload_conf()");
        }
    }

    static String user() {
        return USER;
    }
}
