package de.kirchrath.andy.source.outbound;

/** A Markdown file of a repository: its {@code path} in the repository and its {@code text}. */
public record GitDocument(String path, String text) {
}
