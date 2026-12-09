package de.kirchrath.andy.ask;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;

import de.kirchrath.andy.TestcontainersConfig;
import de.kirchrath.andy.ask.data.entity.AskItem;
import de.kirchrath.andy.ask.data.entity.AskKind;
import de.kirchrath.andy.ask.dto.AskItemDto;
import de.kirchrath.andy.ask.dto.AskKindDto;
import de.kirchrath.andy.ask.dto.AskSearchDto;
import de.kirchrath.andy.ask.services.AskApplicationService;
import de.kirchrath.andy.platform.api.TenantContext;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

/** Optional parts of a search restrict only if they are given and not blank. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class AskSearchIntegrationTest {

    @Autowired
    private TenantApplicationService tenantApplicationService;

    @Autowired
    private TenantContext context;

    @Autowired
    private AskApplicationService service;

    @Autowired
    private JdbcAggregateTemplate template;

    private UUID tenantId;

    @BeforeEach
    void fill() {
        tenantId = UUID.randomUUID();
        context.runGlobal(() -> tenantApplicationService.create(tenantId, "Family"));
        context.runInTenant(tenantId, () -> {
            template.insert(new AskItem(UUID.randomUUID(), AskKind.TASK, "Pack boxes", "", "OPEN", true, null, null, null, List.of("home"), 1,
                    OffsetDateTime.now()));
            template.insert(new AskItem(UUID.randomUUID(), AskKind.NOTE, "Idea", "", null, true, null, null, null, List.of(), 1, OffsetDateTime.now()));
        });
    }

    private List<AskItemDto> search(Set<AskKindDto> kinds, String text, String tag) {
        return context.callInTenant(tenantId, () -> service.search(new AskSearchDto(kinds, text, null, null, null, tag, null)));
    }

    @Test
    void thatMissingOrBlankRestrictionsShouldResultIntoAllItems() {
        assertThat(search(null, null, null)).hasSize(2);
        assertThat(search(Set.of(), "", " ")).hasSize(2);
        assertThat(search(null, "  boxes", null)).hasSize(1);
    }

    @Test
    void thatKindsTagAndTextShouldRestrict() {
        assertThat(search(Set.of(AskKindDto.NOTE), null, null)).extracting(AskItemDto::title).containsExactly("Idea");
        assertThat(search(null, null, "HOME")).extracting(AskItemDto::title).containsExactly("Pack boxes");
        assertThat(search(null, "nothing", null)).isEmpty();
    }
}
