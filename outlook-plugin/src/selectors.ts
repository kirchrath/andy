/**
 * Where the reading pane of Outlook on the web keeps the parts of an email. Outlook changes its markup without notice,
 * so every part has several candidates (German and English labels); the first one that matches wins. Adjust only here.
 */
export const SELECTORS = {
  /** The container of the opened email, searched first so nothing of the list or the folders is read. */
  pane: ['[data-app-section="ConversationContainer"]', '[role="main"]'],
  subject: ['[data-testid="subject"]', '[role="heading"][aria-level="2"]', '[role="heading"]'],
  /** Sender and recipients carry their address in the title or aria-label of the persona. */
  from: ['[data-testid="from"]', '[aria-label^="Von:"]', '[aria-label^="From:"]'],
  to: ['[data-testid="to"] [title]', '[aria-label^="An:"] [title]', '[aria-label^="To:"] [title]'],
  date: ['time[datetime]'],
  attachments: ['[role="listbox"][aria-label*="nhänge"] [title]', '[role="listbox"][aria-label*="ttachments"] [title]'],
  body: [
    '[aria-label="Nachrichtentext"]',
    '[aria-label="Message body"]',
    '[id^="UniqueMessageBody"]',
    '[data-testid="message-body"]',
  ],
  /** The list of emails of the folder and its entries (for the automatic pickup of new emails). */
  list: ['[aria-label="Nachrichtenliste"]', '[aria-label="Message list"]', '[role="listbox"][aria-label*="achricht"]'],
  listItem: ['[role="option"][data-convid]', '[role="option"]'],
  /** An entry is unread when it or a part of it says so. */
  unread: ['[aria-label^="Ungelesen"]', '[aria-label^="Unread"]', '[data-is-unread="true"]'],
  selected: ['[aria-selected="true"]'],
  /** Where the user is typing: no emails are opened for the pickup then. */
  editing: ['input', 'textarea', 'select', '[contenteditable=""]', '[contenteditable="true"]', '[role="textbox"]'],
} as const;
