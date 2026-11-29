import { fileName, formatMail, type OutlookMail } from './mail';

const mail: OutlookMail = {
  from: 'Jürgen Müller <j@andy.test>',
  to: ['Andy <andy@andy.test>', 'other@andy.test'],
  subject: 'Invoice\n 4711',
  date: '2026-11-28T09:30:00+01:00',
  attachments: ['invoice.pdf'],
  text: '\n  Please pay.  \n',
};

describe('formatMail', () => {
  it('that a mail should result into header lines, an empty line and the text', () => {
    // when
    const content = formatMail(mail);

    // then
    expect(content).toBe(
      [
        'From: Jürgen Müller <j@andy.test>',
        'To: Andy <andy@andy.test>',
        'To: other@andy.test',
        'Subject: Invoice 4711',
        'Date: 2026-11-28T09:30:00+01:00',
        'Attachment: invoice.pdf',
        '',
        'Please pay.',
        '',
      ].join('\n'),
    );
  });

  it('that missing parts should result into no header lines for them', () => {
    // when
    const content = formatMail({ from: '', to: [], subject: '  ', attachments: [], text: 'Text' });

    // then
    expect(content).toBe('\n\nText\n');
  });
});

describe('fileName', () => {
  it('that the time and the content should result into a sortable name with a content hash', async () => {
    // when
    const name = await fileName('content', new Date(2026, 10, 28, 9, 5, 7));

    // then
    expect(name).toMatch(/^20261128-090507-[0-9a-f]{8}\.txt$/);
    expect(await fileName('content', new Date(2026, 10, 28, 9, 5, 7))).toBe(name);
    expect(await fileName('other', new Date(2026, 10, 28, 9, 5, 7))).not.toBe(name);
  });
});
