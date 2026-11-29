package de.kirchrath.andy.mail.outbound;

import java.nio.file.Path;

/**
 * @param path    location of the file
 * @param content complete content of the file
 */
public record MailFile(Path path, byte[] content) {
}
