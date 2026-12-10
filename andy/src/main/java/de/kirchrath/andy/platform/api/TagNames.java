package de.kirchrath.andy.platform.api;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The rules for the names of tags, shared by all modules: trimmed, lowercase, single spaces, without a leading "#", cut to
 * {@value #MAX_LENGTH} characters, no empty names, no duplicates.
 */
public final class TagNames {

    public static final int MAX_LENGTH = 30;

    /** How many tags an element keeps. */
    public static final int MAX_PER_ELEMENT = 20;

    private TagNames() {
    }

    /** The normalized names, the first {@code max} of them; {@code null} is no tags. */
    public static List<String> normalize(List<String> tags, int max) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .map(tag -> tag.length() > MAX_LENGTH ? tag.substring(0, MAX_LENGTH).strip() : tag)
                .filter(tag -> !tag.isEmpty())
                .distinct()
                .limit(max)
                .toList();
    }
}
