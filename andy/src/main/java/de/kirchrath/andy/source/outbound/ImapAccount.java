package de.kirchrath.andy.source.outbound;

/** The server settings of a source with the decrypted password; it is not shown by {@code toString}. */
public record ImapAccount(String name, String host, int port, String username, String password, String mailbox) {

    @Override
    public String toString() {
        return "ImapAccount[name=" + name + ", host=" + host + "]";
    }
}
