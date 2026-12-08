package de.kirchrath.andy.source.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ImapAccountTest {

    @Test
    void thatThePasswordShouldNotBePartOfTheStringForm() {
        // given
        var account = new ImapAccount("Private", "mail.example.org", 993, "me", "secret", "INBOX", false);

        // when / then
        assertThat(account.toString()).doesNotContain("secret").doesNotContain("me ");
    }
}
