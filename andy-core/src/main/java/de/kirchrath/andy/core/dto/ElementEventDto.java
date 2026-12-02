package de.kirchrath.andy.core.dto;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import io.swagger.v3.oas.annotations.media.DiscriminatorMapping;
import io.swagger.v3.oas.annotations.media.Schema;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = ElementEventDto.TYPE_PROPERTY)
@JsonSubTypes({
        @JsonSubTypes.Type(name = AndyElementTypeDto.Constants.TASK, value = TaskEventDto.class),
        @JsonSubTypes.Type(name = AndyElementTypeDto.Constants.ALERT, value = AlertEventDto.class),
        @JsonSubTypes.Type(name = AndyElementTypeDto.Constants.APPOINTMENT, value = AppointmentEventDto.class),
        @JsonSubTypes.Type(name = AndyElementTypeDto.Constants.INVOICE, value = InvoiceEventDto.class),
        @JsonSubTypes.Type(name = AndyElementTypeDto.Constants.CONTRACT, value = ContractEventDto.class),
        @JsonSubTypes.Type(name = AndyElementTypeDto.Constants.SHOPPING_ITEM, value = ShoppingItemEventDto.class),
        @JsonSubTypes.Type(name = AndyElementTypeDto.Constants.NOTE, value = NoteEventDto.class),
})
@Schema(
        oneOf = {
                TaskEventDto.class,
                AlertEventDto.class,
                AppointmentEventDto.class,
                InvoiceEventDto.class,
                ContractEventDto.class,
                ShoppingItemEventDto.class,
                NoteEventDto.class,
        },
        discriminatorProperty = ElementEventDto.TYPE_PROPERTY,
        discriminatorMapping = {
                @DiscriminatorMapping(value = AndyElementTypeDto.Constants.TASK, schema = TaskEventDto.class),
                @DiscriminatorMapping(value = AndyElementTypeDto.Constants.ALERT, schema = AlertEventDto.class),
                @DiscriminatorMapping(value = AndyElementTypeDto.Constants.APPOINTMENT, schema = AppointmentEventDto.class),
                @DiscriminatorMapping(value = AndyElementTypeDto.Constants.INVOICE, schema = InvoiceEventDto.class),
                @DiscriminatorMapping(value = AndyElementTypeDto.Constants.CONTRACT, schema = ContractEventDto.class),
                @DiscriminatorMapping(value = AndyElementTypeDto.Constants.SHOPPING_ITEM, schema = ShoppingItemEventDto.class),
                @DiscriminatorMapping(value = AndyElementTypeDto.Constants.NOTE, schema = NoteEventDto.class),
        })
public sealed interface ElementEventDto
        permits TaskEventDto, AlertEventDto, AppointmentEventDto, InvoiceEventDto, ContractEventDto, ShoppingItemEventDto,
                NoteEventDto {

    String TYPE_PROPERTY = "type";

    UUID id();
}
