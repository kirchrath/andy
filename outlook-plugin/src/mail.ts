/** An email as it is read from Outlook in the browser. */
export interface OutlookMail {
  from: string;
  to: string[];
  subject: string;
  /** ISO-8601 with offset; left out when Outlook does not show a machine-readable date. */
  date?: string;
  attachments: string[];
  text: string;
}

/**
 * The file format that andy-mail reads (see andy-mail/README.md): header lines "Name: value" (To and Attachment once
 * per entry), an empty line and the text. Line breaks inside a header value would end the header, so they become spaces.
 */
export function formatMail(mail: OutlookMail): string {
  const header: [string, string | undefined][] = [
    ['From', mail.from],
    ...mail.to.map((to): [string, string] => ['To', to]),
    ['Subject', mail.subject],
    ['Date', mail.date],
    ...mail.attachments.map((name): [string, string] => ['Attachment', name]),
  ];
  const lines = header
    .filter((entry): entry is [string, string] => entry[1] !== undefined && entry[1].trim() !== '')
    .map(([name, value]) => `${name}: ${value.replace(/\s+/g, ' ').trim()}`);
  return `${lines.join('\n')}\n\n${mail.text.trim()}\n`;
}

/** "20261128-093000-1a2b3c4d.txt": the time of saving sorts the files, the hash of the content tells them apart. */
export async function fileName(content: string, now: Date): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(content));
  const hash = [...new Uint8Array(digest)]
    .slice(0, 4)
    .map((byte) => byte.toString(16).padStart(2, '0'))
    .join('');
  const pad = (value: number) => String(value).padStart(2, '0');
  const day = `${String(now.getFullYear())}${pad(now.getMonth() + 1)}${pad(now.getDate())}`;
  const time = `${pad(now.getHours())}${pad(now.getMinutes())}${pad(now.getSeconds())}`;
  return `${day}-${time}-${hash}.txt`;
}
