package de.kirchrath.andy.ask.dto;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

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
public sealed interface AskEventDto {

    /** A piece of the answer text. */
    record Text(String text) implements AskEventDto {
    }

    /** What the model looked up: the tool, its arguments (only those set) and how many elements it found (if it counts). */
    record Step(String tool, Map<String, String> arguments, Long found) implements AskEventDto {
    }

    /** The elements the answer cites. */
    record Sources(List<AskSourceDto> sources) implements AskEventDto {
    }

    record Proposal(AskProposalDto proposal) implements AskEventDto {
    }

    /** The answer is complete; {@code toolCallsLimited} tells that the model had to answer with what it had found. */
    record Done(boolean toolCallsLimited) implements AskEventDto {
    }

    /** The question could not be answered; {@code code} is {@code NOT_CONFIGURED}, {@code NO_TOOL_SUPPORT}, {@code NO_ANSWER} or {@code FAILED}. */
    record Error(String code, String message) implements AskEventDto {
    }
}
