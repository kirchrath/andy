import { describe, expect, it } from 'vitest';

import { sourceFields } from './sourceFields';

describe('sourceFields', () => {
  it.each([
    ['MAIL_IMAP', { imap: true, url: false, password: true, consent: false }],
    ['CALENDAR_CALDAV', { imap: false, url: true, password: true, consent: false }],
    ['MARKDOWN_GIT', { imap: false, url: true, password: true, consent: false }],
    ['MAIL_GMAIL', { imap: false, url: false, password: false, consent: true }],
    ['CALENDAR_MICROSOFT', { imap: false, url: false, password: false, consent: true }],
  ] as const)('that the type %s should result into its fields', (type, fields) => {
    expect(sourceFields(type)).toEqual(fields);
  });
});
