import type { SourceTypeDto } from '../api';

export const SOURCE_TYPES: readonly SourceTypeDto[] = [
  'MAIL_IMAP',
  'MAIL_GMAIL',
  'MAIL_MICROSOFT',
  'CALENDAR_CALDAV',
  'CALENDAR_GOOGLE',
  'CALENDAR_MICROSOFT',
  'MARKDOWN_GIT',
];

/** Which fields a source of a type has. */
export interface SourceFields {
  /** Server, port and mailbox of an IMAP account. */
  imap: boolean;
  /** Exclusion rules for the mails. */
  mail: boolean;
  /** Address of a calendar or repository. */
  url: boolean;
  /** Password or token; providers with consent have none. */
  password: boolean;
  /** Access is allowed at the provider instead of by password. */
  consent: boolean;
}

export function sourceFields(type: SourceTypeDto): SourceFields {
  const imap = type === 'MAIL_IMAP';
  const url = type === 'CALENDAR_CALDAV' || type === 'MARKDOWN_GIT';
  const mail = type === 'MAIL_IMAP' || type === 'MAIL_GMAIL' || type === 'MAIL_MICROSOFT';
  return { imap, mail, url, password: imap || url, consent: !imap && !url };
}
