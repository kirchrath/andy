export const MAX_TAGS = 20;
export const MAX_TAG_LENGTH = 30;

/** Same rules as the backends: trimmed, lowercase, single spaces, without a leading "#", cut to the maximum length. */
export function normalizeTag(raw: string): string {
  const tag = raw.trim().replace(/^#+/, '').trim().toLowerCase().replace(/\s+/g, ' ');
  return tag.length > MAX_TAG_LENGTH ? tag.slice(0, MAX_TAG_LENGTH).trim() : tag;
}
