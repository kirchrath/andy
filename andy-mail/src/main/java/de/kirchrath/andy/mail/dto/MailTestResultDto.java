package de.kirchrath.andy.mail.dto;

/**
 * @param ok      whether the account could be reached and the folder opened
 * @param message empty on success, otherwise why not
 */
public record MailTestResultDto(boolean ok, String message) {
}
