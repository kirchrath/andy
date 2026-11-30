import { addButton, addToggle, BUTTON_ID, TOGGLE_ID } from './button';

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

describe('addToggle', () => {
  beforeEach(() => {
    document.body.replaceChildren();
  });

  it('that the toggle should show the status, call the action on click and be added once', () => {
    // given
    const onToggle = vi.fn();
    addToggle(document, vi.fn(), 'off');

    // when
    const toggle = addToggle(document, onToggle, 'off');
    const element = document.getElementById(TOGGLE_ID) as HTMLElement;
    element.click();

    // then
    expect(document.querySelectorAll(`#${TOGGLE_ID}`)).toHaveLength(1);
    expect(onToggle).toHaveBeenCalledOnce();
    expect(element.textContent).toBe('Auto: aus');
    expect(element.getAttribute('aria-pressed')).toBe('false');
    toggle.setStatus('on');
    expect(element.textContent).toBe('Auto: an');
    expect(element.getAttribute('aria-pressed')).toBe('true');
    toggle.setStatus('working');
    expect(element.textContent).toBe('Auto: holt ab …');
    toggle.setStatus('needs-permission');
    expect(element.textContent).toBe('Auto: „An Andy“ klicken');
  });
});
