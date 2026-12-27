package de.kirchrath.andy.analysis.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param planInterval pause between two runs of the planner
 * @param maxQueued    how many inputs of one tenant may be in analysis at the same time
 * @param lease        after this time a job nobody finished counts as failed
 * @param maxAttempts  after so many failed analyses an input is {@code FAILED}
 * @param backoffBase  the pause after the first failed analysis; it doubles with every one up to {@code backoffMax}
 * @param unreachableInterval the pause before inputs that wait for an unreachable AI provider are tried again
 * @param reachTimeout how long connecting to the AI provider may take before it counts as unreachable
 * @param timeout      how long the AI may take for one input
 * @param taskPrompt   the prompt that extracts the tasks of an input
 * @param appointmentPrompt the prompt that extracts the appointments of an input
 * @param notePrompt   the prompt that extracts the notes of an input
 * @param shoppingPrompt the prompt that extracts the instructions for the shopping list of an input
 * @param contractPrompt the prompt that extracts the contracts of an input
 * @param invoicePrompt the prompt that extracts the invoices of an input
 * @param projectPrompt the prompt that decides the project of an input
 * @param planner      whether the planner runs at all
 */
@ConfigurationProperties("app.analysis")
public record AnalysisProperties(
        Duration planInterval,
        int maxQueued,
        Duration lease,
        int maxAttempts,
        Duration backoffBase,
        Duration backoffMax,
        Duration unreachableInterval,
        Duration reachTimeout,
        Duration timeout,
        Resource taskPrompt,
        Resource appointmentPrompt,
        Resource notePrompt,
        Resource shoppingPrompt,
        Resource contractPrompt,
        Resource invoicePrompt,
        Resource projectPrompt,
        boolean planner) {
}
