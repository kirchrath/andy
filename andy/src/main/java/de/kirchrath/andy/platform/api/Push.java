package de.kirchrath.andy.platform.api;

/**
 * Sends signals (a DTO with an id; the client loads the data via REST) to the browsers, for the tenant of the current
 * context; without a tenant it is an error. Modules send after the commit of their change.
 */
public interface Push {

    /** To every member of the tenant who has it open: {@code /topic/tenants/{tenantId}/{path}}. */
    void toTenant(String path, Object signal);

    /**
     * To the sessions of one user (the {@code sub} of the token) who has the tenant open:
     * {@code /user/queue/tenants/{tenantId}/{path}}.
     */
    void toUser(String user, String path, Object signal);
}
