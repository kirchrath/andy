package de.kirchrath.andy.source.outbound;

import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

/** Turns the HTML of an email into readable text with line breaks. */
@Component
public class HtmlTextConverter {

    private static final String LINE_BREAK = "\n";
    private static final String LINE_BREAKING_ELEMENTS = "p, div, li, tr, h1, h2, h3, h4, h5, h6";

    public String toText(String html) {
        var document = Jsoup.parse(html);
        document.select(LINE_BREAKING_ELEMENTS).after(LINE_BREAK);
        return document.body().wholeText()
                .replace(' ', ' ')
                .replaceAll("[ \\t\\x0B\\f\\r]+\\n", LINE_BREAK)
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
    }
}
