package de.kirchrath.andy.contract.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param taskTitle       title of the task to cancel a contract; {@code %s} is the title of the contract
 * @param taskDescription description of that task; the first {@code %s} is the last day to cancel, the second the provider (empty
 *                        if unknown)
 * @param defaultLeadWeeks how many weeks before the last day to cancel the task is due when a contract sets nothing
 */
@ConfigurationProperties("app.contract")
public record ContractProperties(String taskTitle, String taskDescription, int defaultLeadWeeks) {
}
