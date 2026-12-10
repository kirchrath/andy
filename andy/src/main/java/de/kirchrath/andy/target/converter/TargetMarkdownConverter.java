package de.kirchrath.andy.target.converter;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import de.kirchrath.andy.target.dto.TargetElement;

/**
 * Makes the Markdown file of a note: Front Matter (id, version, tags, status), the title as heading, the summary and the link
 * to Andy. The name of the file is the title and the first characters of the id, so a note of the same title does not
 * overwrite another one; it is made when the note is first sent and kept afterwards.
 */
@Component
public class TargetMarkdownConverter {

    private static final int MAX_NAME = 80;
    private static final int SHORT_ID = 8;

    public String fileName(TargetElement element) {
        var title = element.title().replaceAll("[\\\\/:*?\"<>|#^\\[\\]\\p{Cntrl}]", " ").replaceAll("\\s+", " ").strip();
        if (title.length() > MAX_NAME) {
            title = title.substring(0, MAX_NAME).strip();
        }
        return (title.isEmpty() ? "note" : title) + "-" + element.id().toString().substring(0, SHORT_ID) + ".md";
    }

    public String toContent(TargetElement element) {
        var tags = element.tags() == null ? List.<String>of() : element.tags();
        var out = new StringBuilder("---\n");
        out.append("andy-id: ").append(element.id()).append('\n');
        out.append("andy-version: ").append(element.version()).append('\n');
        out.append("tags: [").append(tags.stream().map(TargetMarkdownConverter::quote).collect(Collectors.joining(", ")))
                .append("]\n");
        out.append("status: ").append(element.archived() ? "archived" : "active").append("\n---\n\n");
        out.append("# ").append(element.title().replaceAll("\\s*\\R\\s*", " ").strip()).append("\n\n");
        if (element.description() != null && !element.description().isBlank()) {
            out.append(element.description().strip()).append("\n\n");
        }
        return out.append("[Open in Andy](").append(element.link()).append(")\n").toString();
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
