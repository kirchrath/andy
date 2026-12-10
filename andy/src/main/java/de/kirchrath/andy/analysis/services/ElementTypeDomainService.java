package de.kirchrath.andy.analysis.services;

import java.util.Arrays;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.kirchrath.andy.analysis.data.entity.DisabledElementType;
import de.kirchrath.andy.analysis.data.entity.ElementType;
import de.kirchrath.andy.analysis.data.repository.DisabledElementTypeRepository;
import de.kirchrath.andy.analysis.dto.ElementTypeDto;
import de.kirchrath.andy.analysis.dto.ElementTypeSettingDto;
import de.kirchrath.andy.analysis.dto.ElementTypeSettingListDto;
import de.kirchrath.andy.analysis.exception.ElementTypeForbiddenException;
import de.kirchrath.andy.platform.api.TenantRole;

/** Which element types the analysis of the tenant of the context looks for; only an owner may see and change that. */
@Service
@Transactional
public class ElementTypeDomainService {

    private final DisabledElementTypeRepository repository;

    public ElementTypeDomainService(DisabledElementTypeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ElementTypeSettingListDto list(TenantRole role) {
        checkOwner(role);
        var disabled = repository.findAll().stream().map(DisabledElementType::type).toList();
        var items = Arrays.stream(ElementType.values())
                .map(type -> new ElementTypeSettingDto(ElementTypeDto.valueOf(type.name()), !disabled.contains(type)))
                .toList();
        return new ElementTypeSettingListDto(items);
    }

    /** Switches a type on or off; repeating it changes nothing. */
    public ElementTypeSettingDto set(ElementTypeDto typeDto, boolean active, TenantRole role) {
        checkOwner(role);
        var type = ElementType.valueOf(typeDto.name());
        var disabled = repository.findByType(type);
        if (active) {
            disabled.ifPresent(repository::delete);
        } else if (disabled.isEmpty()) {
            repository.save(DisabledElementType.builder().type(type).build());
        }
        return new ElementTypeSettingDto(typeDto, active);
    }

    private static void checkOwner(TenantRole role) {
        if (role != TenantRole.OWNER) {
            throw new ElementTypeForbiddenException();
        }
    }

    @Transactional(readOnly = true)
    public boolean isEnabled(ElementTypeDto type) {
        return repository.findByType(ElementType.valueOf(type.name())).isEmpty();
    }
}
