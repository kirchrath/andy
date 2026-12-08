package de.kirchrath.andy.source.outbound;

import java.util.List;

/**
 * What changed in a calendar since a sync token.
 *
 * @param syncToken the token for the next read
 * @param full      the changes are all entries (there was no token, or the server did not know it any more), so entries that
 *                  are missing cannot be told apart from deleted ones
 * @param changed   the entries that are new or changed
 * @param removed   the addresses of the entries that were deleted
 */
public record CaldavChanges(String syncToken, boolean full, List<CalendarResource> changed, List<String> removed) {
}
