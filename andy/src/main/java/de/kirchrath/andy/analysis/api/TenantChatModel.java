package de.kirchrath.andy.analysis.api;

import org.springframework.ai.chat.model.ChatModel;

/**
 * The chat model of the AI provider of a tenant and the limits of the questions to Andy that its setting holds.
 *
 * @param maxToolCalls how many tool calls the AI may make for one question
 * @param maxResults   how many hits one search returns
 */
public record TenantChatModel(ChatModel model, int maxToolCalls, int maxResults) {
}
