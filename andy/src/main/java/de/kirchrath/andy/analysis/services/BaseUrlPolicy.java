package de.kirchrath.andy.analysis.services;

import de.kirchrath.andy.analysis.data.entity.AiProviderType;

/** Which addresses of an AI provider the service may call; differs between server and local edition. */
public interface BaseUrlPolicy {

    /** @throws de.kirchrath.andy.analysis.exception.InvalidBaseUrlException if the address may not be used */
    void check(AiProviderType type, String baseUrl);
}
