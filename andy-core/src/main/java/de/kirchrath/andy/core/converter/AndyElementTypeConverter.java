package de.kirchrath.andy.core.converter;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.core.data.entity.AndyElementType;
import de.kirchrath.andy.core.dto.AndyElementTypeDto;

@Component
public class AndyElementTypeConverter {

    private final AndyElementTypeMapper andyElementTypeMapper;

    public AndyElementTypeConverter(AndyElementTypeMapper andyElementTypeMapper) {
        this.andyElementTypeMapper = andyElementTypeMapper;
    }

    public AndyElementType toEntity(AndyElementTypeDto type) {
        return andyElementTypeMapper.toEntity(type);
    }
}
