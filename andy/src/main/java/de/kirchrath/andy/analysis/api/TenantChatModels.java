package de.kirchrath.andy.analysis.api;

import java.util.Optional;

/** Gives the modules the AI provider of the tenant of the context without the API key; implemented in the analysis module. */
public interface TenantChatModels {

    /** @return the chat model of the AI setting of the tenant; empty if the tenant has none */
    Optional<TenantChatModel> current();
}
