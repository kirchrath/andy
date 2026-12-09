package de.kirchrath.andy.tenant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import de.kirchrath.andy.tenant.exception.LastTenantException;
import de.kirchrath.andy.tenant.exception.TenantNotFoundException;
import de.kirchrath.andy.tenant.inbound.LocalTenantController;
import de.kirchrath.andy.tenant.inbound.LocalTenantExceptionHandler;
import de.kirchrath.andy.tenant.services.TenantApplicationService;

class LocalTenantControllerTest {

    private final TenantApplicationService service = mock(TenantApplicationService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new LocalTenantController(service))
            .setControllerAdvice(new LocalTenantExceptionHandler())
            .setValidator(validator())
            .build();

    @Test
    void thatCreatingATenantShouldResultIntoTheNewTenantAsOwner() throws Exception {
        // when
        var result = mockMvc.perform(post("/tenants").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Work\"}"));

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Work"))
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andExpect(jsonPath("$.id").exists());
        verify(service).createLocal(any(UUID.class), eq("Work"));
    }

    @Test
    void thatABlankNameShouldResultIntoBadRequest() throws Exception {
        // when
        var result = mockMvc.perform(post("/tenants").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\" \"}"));

        // then
        result.andExpect(status().isBadRequest());
        verify(service, never()).createLocal(any(), any());
    }

    @Test
    void thatRenamingATenantShouldResultIntoTheNewName() throws Exception {
        // given
        var id = UUID.randomUUID();

        // when
        var result = mockMvc.perform(put("/tenants/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Home\"}"));

        // then
        result.andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Home"))
                .andExpect(jsonPath("$.id").value(id.toString()));
        verify(service).rename(id, "Home");
    }

    @Test
    void thatRenamingAnUnknownTenantShouldResultIntoNotFound() throws Exception {
        // given
        var id = UUID.randomUUID();
        doThrow(new TenantNotFoundException("unknown")).when(service).rename(id, "Home");

        // when
        var result = mockMvc.perform(put("/tenants/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Home\"}"));

        // then
        result.andExpect(status().isNotFound());
    }

    @Test
    void thatDeletingATenantShouldResultIntoNoContent() throws Exception {
        // given
        var id = UUID.randomUUID();

        // when
        var result = mockMvc.perform(delete("/tenants/" + id));

        // then
        result.andExpect(status().isNoContent());
        verify(service).deleteUnlessLast(id);
    }

    @Test
    void thatDeletingTheLastTenantShouldResultIntoConflict() throws Exception {
        // given
        var id = UUID.randomUUID();
        doThrow(new LastTenantException("last")).when(service).deleteUnlessLast(id);

        // when
        var result = mockMvc.perform(delete("/tenants/" + id));

        // then
        result.andExpect(status().isConflict());
    }

    @Test
    void thatDeletingAnUnknownTenantShouldResultIntoNotFound() throws Exception {
        // given
        var id = UUID.randomUUID();
        doThrow(new TenantNotFoundException("unknown")).when(service).deleteUnlessLast(id);

        // when
        var result = mockMvc.perform(delete("/tenants/" + id));

        // then
        result.andExpect(status().isNotFound());
    }

    private static LocalValidatorFactoryBean validator() {
        var validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        return validator;
    }
}
