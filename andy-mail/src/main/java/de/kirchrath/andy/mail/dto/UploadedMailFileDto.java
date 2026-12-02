package de.kirchrath.andy.mail.dto;

/**
 * A file the user dropped into the user interface.
 *
 * @param filename the name of the file; its extension ({@code .eml} or {@code .msg}) tells the format
 * @param content  the bytes of the file
 */
public record UploadedMailFileDto(String filename, byte[] content) {
}
