package de.kirchrath.andy.document.dto;

/** A file to download: its name, type and bytes (not part of the API description, the content is the response body). */
public record DocumentFileDto(String fileName, String contentType, byte[] content) {

    @Override
    public String toString() {
        return "DocumentFileDto[fileName=" + fileName + ", size=" + content.length + "]";
    }
}
