import { extractMail } from './extract';

function page(html: string): Document {
  return new DOMParser().parseFromString(`<body>${html}</body>`, 'text/html');
}

describe('extractMail', () => {
  it('that an open email should result into its parts', () => {
    // given
    const document = page(`
      <div role="listbox"><div title="Other mail in the list">x</div></div>
      <div data-app-section="ConversationContainer">
        <div role="heading" aria-level="2" title="Invoice 4711">Invoice 4711</div>
        <div data-testid="from" title="Power company &lt;billing@power.test&gt;">Power company</div>
        <div data-testid="to"><span title="Andy &lt;andy@andy.test&gt;">Andy</span><span> </span></div>
        <time datetime="2026-11-28T09:30:00+01:00">Fr 28.11.</time>
        <div role="listbox" aria-label="Anhänge"><div title="invoice.pdf">invoice.pdf</div></div>
        <div aria-label="Nachrichtentext">
          <style>p { color: red }</style><script>alert(1)</script>
          <p>Please pay<br>42 EUR</p><div>by Friday</div>
        </div>
      </div>`);

    // when
    const mail = extractMail(document);

    // then
    expect(mail).toEqual({
      from: 'Power company <billing@power.test>',
      to: ['Andy <andy@andy.test>'],
      subject: 'Invoice 4711',
      date: '2026-11-28T09:30:00+01:00',
      attachments: ['invoice.pdf'],
      text: expect.stringMatching(/^\s*Please pay\n42 EUR\n+by Friday\s*$/) as string,
    });
    expect(mail?.text).not.toContain('alert');
    expect(mail?.text).not.toContain('color');
  });

  it('that a page without a pane and a body should result into no email', () => {
    // when / then
    expect(extractMail(page('<div role="main"><p>Select an item to read</p></div>'))).toBeUndefined();
  });

  it('that only the body should result into an email with empty header parts', () => {
    // given
    const document = page('<div id="UniqueMessageBody_1">Hello</div>');

    // when
    const mail = extractMail(document);

    // then
    expect(mail).toEqual({ from: '', to: [], subject: '', attachments: [], text: 'Hello' });
  });

  it('that a date without offset or an unreadable date should result into no date', () => {
    // given
    const body = '<div aria-label="Message body">Text</div>';

    // when / then
    expect(extractMail(page(`<time datetime="2026-11-28T09:30:00">x</time>${body}`))).not.toHaveProperty('date');
    expect(extractMail(page(`<time datetime="2026-13-99T99:99:99Z">x</time>${body}`))).not.toHaveProperty('date');
    expect(extractMail(page(`<time>x</time>${body}`))).not.toHaveProperty('date');
  });

  it('that a label without a title should result into its text', () => {
    // given
    const document = page('<div aria-label="Von: Jürgen"> Jürgen </div><div aria-label="Message body">Text</div>');

    // when
    const mail = extractMail(document);

    // then
    expect(mail?.from).toBe('Jürgen');
  });
});
