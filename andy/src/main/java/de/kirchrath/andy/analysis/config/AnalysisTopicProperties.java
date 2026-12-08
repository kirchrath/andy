package de.kirchrath.andy.analysis.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param analysisJob  the jobs for the workers, one per input (published and consumed by the module)
 * @param analysisTask the tasks found in an input (published)
 * @param analysisAppointment the appointments found in an input (published)
 * @param analysisNote the notes found in an input (published)
 * @param analysisShopping the instructions for the shopping list found in an input (published)
 * @param analysisContract the contracts found in an input (published)
 * @param analysisInvoice the invoices found in an input (published)
 * @param analysisProject the projects the AI proposes for inputs (published)
 */
@ConfigurationProperties("app.kafka.topics")
public record AnalysisTopicProperties(String analysisJob, String analysisTask, String analysisAppointment,
        String analysisNote, String analysisShopping, String analysisContract, String analysisInvoice, String analysisProject) {
}
