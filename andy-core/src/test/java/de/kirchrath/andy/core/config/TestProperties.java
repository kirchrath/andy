package de.kirchrath.andy.core.config;

import org.springframework.core.io.ClassPathResource;

public final class TestProperties {

    private TestProperties() {
    }

    public static TopicProperties topics() {
        return new TopicProperties("andy_core_task", "andy_core_alert", "andy_core_appointment", "andy_core_invoice",
                "andy_core_contract", "andy_core_shopping_item", "andy_core_note", "andy_mail_email", "andy_core_email_retry", "andy_project_project",
                "andy_core_project_retry", "andy_core_project", "andy_task_task", "andy_note_note",
                "andy_appointment_appointment", "andy_alert_alert", "andy_core_task_changes_retry", "andy_core_note_changes_retry",
                "andy_core_appointment_changes_retry", "andy_core_alert_changes_retry", "andy_core_dlt");
    }

    public static PromptProperties prompts() {
        return new PromptProperties(
                new ClassPathResource("prompts/classification.st"),
                new ClassPathResource("prompts/qualification/task.st"),
                new ClassPathResource("prompts/qualification/alert.st"),
                new ClassPathResource("prompts/qualification/appointment.st"),
                new ClassPathResource("prompts/qualification/invoice.st"),
                new ClassPathResource("prompts/qualification/contract.st"),
                new ClassPathResource("prompts/qualification/shopping-item.st"),
                new ClassPathResource("prompts/qualification/note.st"),
                new ClassPathResource("prompts/project.st"));
    }
}
