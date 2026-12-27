package de.kirchrath.andy.platform.push;

import java.util.UUID;

import tools.jackson.databind.JsonNode;

/**
 * A signal on its way to the other running instances.
 *
 * @param instance the instance that sent it; it has served its own browsers already
 * @param tenantId the tenant of the signal
 * @param user     the user it is for, {@code null} for all members of the tenant
 * @param path     the path of the signal below the topics or queues of the tenant
 * @param signal   the signal itself
 */
public record PushBroadcast(UUID instance, UUID tenantId, String user, String path, JsonNode signal) {
}
