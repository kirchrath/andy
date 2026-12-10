package de.kirchrath.andy.source.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.kirchrath.andy.source.outbound.FetchedMail;

class MailExclusionsTest {

    private static final FetchedMail MAIL = new FetchedMail(1, "Shop <Deals@Shop.de>", "Big SALE", "Buy now", List.of());

    @Test
    void thatSenderSubjectAndTextShouldMatchIgnoringCase() {
        assertThat(new MailExclusions(List.of("@shop.de"), List.of(), List.of()).excludes(MAIL)).isTrue();
        assertThat(new MailExclusions(List.of(), List.of("sale"), List.of()).excludes(MAIL)).isTrue();
        assertThat(new MailExclusions(List.of(), List.of(), List.of("buy")).excludes(MAIL)).isTrue();
    }

    @Test
    void thatNoRuleOrAnotherFieldShouldNotMatchAndMissingValuesShouldBeSafe() {
        assertThat(new MailExclusions(List.of(), List.of(), List.of()).excludes(MAIL)).isFalse();
        assertThat(new MailExclusions(List.of("sale"), List.of(), List.of()).excludes(MAIL)).isFalse();
        assertThat(new MailExclusions(List.of("x"), List.of("y"), List.of("z"))
                .excludes(new FetchedMail(1, null, null, null, List.of()))).isFalse();
    }
}
