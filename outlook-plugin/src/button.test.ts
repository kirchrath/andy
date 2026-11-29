import { addButton, BUTTON_ID } from './button';

describe('addButton', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    document.body.replaceChildren();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('that the button should send on click, show the result and return to its label', async () => {
    // given
    const send = vi.fn(() => Promise.resolve('sent' as const));
    const button = addButton(document, send);

    // when
    button.click();
    expect(button.disabled).toBe(true);
    await vi.advanceTimersByTimeAsync(0);

    // then
    expect(send).toHaveBeenCalledOnce();
    expect(button.textContent).toBe('An Andy gesendet');
    expect(button.disabled).toBe(false);
    await vi.advanceTimersByTimeAsync(4000);
    expect(button.textContent).toBe('An Andy');
  });

  it('that adding the button again should result into one button', () => {
    // when
    addButton(document, () => Promise.resolve('sent'));
    addButton(document, () => Promise.resolve('sent'));

    // then
    expect(document.querySelectorAll(`#${BUTTON_ID}`)).toHaveLength(1);
  });
});
