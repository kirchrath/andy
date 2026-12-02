package de.kirchrath.andy.ask.dto;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import io.swagger.v3.oas.annotations.media.DiscriminatorMapping;
import io.swagger.v3.oas.annotations.media.Schema;

/** What the answer to a question consists of, in the order it happens; sent as server-sent events. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = AskEventDto.Text.class, name = "text"),
    @JsonSubTypes.Type(value = AskEventDto.Step.class, name = "step"),
    @JsonSubTypes.Type(value = AskEventDto.Sources.class, name = "sources"),
    @JsonSubTypes.Type(value = AskEventDto.Proposal.class, name = "proposal"),
    @JsonSubTypes.Type(value = AskEventDto.Done.class, name = "done"),
    @JsonSubTypes.Type(value = AskEventDto.Error.class, name = "error")
})
@Schema(
        oneOf = {AskEventDto.Text.class, AskEventDto.Step.class, AskEventDto.Sources.class, AskEventDto.Proposal.class,
            AskEventDto.Done.class, AskEventDto.Error.class},
        discriminatorProperty = "type",
        discriminatorMapping = {
            @DiscriminatorMapping(value = "text", schema = AskEventDto.Text.class),
            @DiscriminatorMapping(value = "step", schema = AskEventDto.Step.class),
            @DiscriminatorMapping(value = "sources", schema = AskEventDto.Sources.class),
            @DiscriminatorMapping(value = "proposal", schema = AskEventDto.Proposal.class),
            @DiscriminatorMapping(value = "done", schema = AskEventDto.Done.class),
            @DiscriminatorMapping(value = "error", schema = AskEventDto.Error.class)
        })
public sealed interface AskEventDto {

    /** A piece of the answer text. */
    @Schema(name = "AskTextEventDto")
    record Text(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String text) implements AskEventDto {
    }

    /** What the model looked up: the tool, its arguments (only those set) and how many elements it found (if it counts). */
    @Schema(name = "AskStepEventDto")
    record Step(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tool, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Map<String, String> arguments, Long found) implements AskEventDto {
    }

    /** The elements the answer cites. */
    @Schema(name = "AskSourcesEventDto")
    record Sources(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AskSourceDto> sources) implements AskEventDto {
    }

    @Schema(name = "AskProposalEventDto")
    record Proposal(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) AskProposalDto proposal) implements AskEventDto {
    }

    /** The answer is complete; {@code toolCallsLimited} tells that the model had to answer with what it had found. */
    @Schema(name = "AskDoneEventDto")
    record Done(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean toolCallsLimited) implements AskEventDto {
    }

    /** The question could not be answered; {@code code} is {@code NOT_CONFIGURED}, {@code NO_TOOL_SUPPORT}, {@code NO_ANSWER} or {@code FAILED}. */
    @Schema(name = "AskErrorEventDto")
    record Error(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String code, @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String message) implements AskEventDto {
    }
}
