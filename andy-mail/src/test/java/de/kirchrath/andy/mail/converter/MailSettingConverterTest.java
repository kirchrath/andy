package de.kirchrath.andy.mail.converter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import de.kirchrath.andy.mail.data.entity.LifeArea;
import de.kirchrath.andy.mail.data.entity.MailAccountSetting;
import de.kirchrath.andy.mail.data.entity.MailDirectorySetting;
import de.kirchrath.andy.mail.dto.LifeAreaDto;
import de.kirchrath.andy.mail.dto.MailAccountSettingDataDto;
import de.kirchrath.andy.mail.dto.MailDirectorySettingDataDto;

class MailSettingConverterTest {

    private final MailSettingConverter converter = new MailSettingConverter(new MailSettingMapperImpl());

    @ParameterizedTest
    @EnumSource(LifeAreaDto.class)
    void thatTheAreaOfAnAccountShouldBeConvertedByName(LifeAreaDto area) {
        // when
        var setting = converter.toEntity("work", new MailAccountSettingDataDto("me@x", "imap.x", 993, "INBOX", area));

        // then
        assertThat(setting.area()).isEqualTo(LifeArea.valueOf(area.name()));
        assertThat(setting.name()).isEqualTo("work");
        assertThat(setting.port()).isEqualTo(993);
    }

    @Test
    void thatAnAccountShouldBecomeAListItemWithThePasswordFlag() {
        // given
        var setting = MailAccountSetting.builder().name("a").username("u").host("h").port(1).folder("f")
                .area(LifeArea.WORK).build();

        // when
        var item = converter.toListItem(setting, true);

        // then
        assertThat(item.name()).isEqualTo("a");
        assertThat(item.passwordSet()).isTrue();
        assertThat(item.data()).isEqualTo(new MailAccountSettingDataDto("u", "h", 1, "f", LifeAreaDto.WORK));
    }

    @Test
    void thatADirectoryShouldConvertBothWays() {
        // given
        var entity = converter.toEntity("outlook", new MailDirectorySettingDataDto("/in", LifeAreaDto.PERSONAL));

        // when
        var item = converter.toListItem(entity);

        // then
        assertThat(entity).isEqualTo(MailDirectorySetting.builder().name("outlook").path("/in").area(LifeArea.PERSONAL).build());
        assertThat(item.name()).isEqualTo("outlook");
        assertThat(item.data()).isEqualTo(new MailDirectorySettingDataDto("/in", LifeAreaDto.PERSONAL));
    }
}
