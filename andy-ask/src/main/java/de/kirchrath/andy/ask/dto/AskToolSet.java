package de.kirchrath.andy.ask.dto;

import java.util.List;

import org.springframework.ai.tool.ToolCallback;


/** What the model may use for one question: its tools, how many calls are left and which elements it has seen. */
public interface AskToolSet {

    List<ToolCallback> callbacks();

    /** Whether a tool call was refused because the model had used all its tool calls. */
    boolean limited();

    /** The elements the answer cites with {@code [src:<id>]} that the tools returned; others are ignored. */
    List<AskSourceDto> sources(String answer);
}
