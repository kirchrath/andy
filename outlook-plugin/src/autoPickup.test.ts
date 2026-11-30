import { createAutoPickup, SCAN_SECONDS, type AutoPickupDependencies, type PickupStatus } from './autoPickup';
import type { SendResult } from './send';
import { createSettings, type KeyValueStorage } from './settings';

function memory(): KeyValueStorage {
  const data = new Map<string, string>();
  return {
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => {
      data.set(key, value);
    },
  };
}

interface MailSpec {
  convid: string;
  subject: string;
  unread?: boolean;
}

/** An Outlook with a list; opening an entry shows its email in the reading pane after a click. */
function outlook(mails: MailSpec[], selected?: string) {
  const items = mails
    .map(
      ({ convid, subject, unread }) =>
        `<div role="option" data-convid="${convid}"${unread === true ? ' aria-label="Ungelesen x"' : ''}` +
        `${convid === selected ? ' aria-selected="true"' : ''}>${subject}</div>`,
    )
    .join('');
  document.body.innerHTML =
    `<div aria-label="Nachrichtenliste">${items}</div>` +
    '<div data-app-section="ConversationContainer"><div role="heading" aria-level="2" data-testid="subject"></div>' +
    '<div aria-label="Message body"></div></div>';
  const subject = document.querySelector('[data-testid="subject"]') as HTMLElement;
  const body = document.querySelector('[aria-label="Message body"]') as HTMLElement;
  const clicked: string[] = [];
  document.querySelectorAll<HTMLElement>('[role="option"]').forEach((option) => {
    option.addEventListener('click', () => {
      clicked.push(option.dataset['convid'] ?? '');
      document.querySelectorAll('[aria-selected]').forEach((other) => {
        other.removeAttribute('aria-selected');
      });
      option.setAttribute('aria-selected', 'true');
      subject.textContent = option.textContent;
      body.textContent = `Text of ${option.textContent}`;
    });
  });
  return { clicked, subject, body };
}

function setup(overrides: Partial<AutoPickupDependencies> = {}) {
  const settings = createSettings(memory());
  const statuses: PickupStatus[] = [];
  const stopTimer = vi.fn();
  const stopObserving = vi.fn();
  const triggers: { timer?: () => void; observer?: () => void } = {};
  const send = vi.fn((): Promise<SendResult> => Promise.resolve('sent'));
  const dependencies: AutoPickupDependencies = {
    document,
    settings,
    send,
    hasPermission: () => Promise.resolve(true),
    onStatus: (status) => statuses.push(status),
    wait: () => Promise.resolve(),
    every: (_seconds, action) => {
      triggers.timer = action;
      return stopTimer;
    },
    observe: (_target, action) => {
      triggers.observer = action;
      return stopObserving;
    },
    ...overrides,
  };
  return { pickup: createAutoPickup(dependencies), settings, statuses, send, stopTimer, stopObserving, triggers };
}

/** Lets the debounce and the scan that follows run. */
const settle = () =>
  vi.waitFor(() => undefined, { interval: 1 }).then(() => new Promise((resolve) => setTimeout(resolve, 20)));

describe('createAutoPickup', () => {
  afterEach(() => {
    (document.activeElement as HTMLElement | null)?.blur();
  });

  it('that switching on should remember the unread entries so that only newer ones are picked up', async () => {
    // given
    const page = outlook([
      { convid: 'c1', subject: 'Old', unread: true },
      { convid: 'c0', subject: 'Older' },
    ]);
    const { pickup, settings, statuses, send } = setup();

    // when
    pickup.enable();
    await settle();

    // then
    expect(pickup.isEnabled()).toBe(true);
    expect(settings.isSeen('c1|Old')).toBe(true);
    expect(send).not.toHaveBeenCalled();
    expect(page.clicked).toEqual([]);
    expect(statuses).toEqual(['on']);
  });

  it('that a new unread email should result into opening, sending and opening the previous entry again', async () => {
    // given
    const page = outlook([{ convid: 'c1', subject: 'Read', unread: false }], 'c1');
    const { pickup, settings, statuses, send, triggers } = setup();
    pickup.enable();
    document
      .querySelector('[aria-label="Nachrichtenliste"]')
      ?.insertAdjacentHTML('afterbegin', '<div role="option" data-convid="c2" aria-label="Ungelesen y">Invoice</div>');
    const added = document.querySelector<HTMLElement>('[data-convid="c2"]') as HTMLElement;
    added.addEventListener('click', () => {
      document.querySelectorAll('[aria-selected]').forEach((other) => {
        other.removeAttribute('aria-selected');
      });
      added.setAttribute('aria-selected', 'true');
      page.subject.textContent = 'Invoice';
      page.body.textContent = 'Please pay';
    });

    // when
    triggers.observer?.();
    await settle();

    // then
    expect(send).toHaveBeenCalledOnce();
    expect(settings.isSeen('c2|Invoice')).toBe(true);
    expect(page.clicked).toEqual(['c1']);
    expect(document.querySelector('[aria-selected="true"]')?.getAttribute('data-convid')).toBe('c1');
    expect(statuses).toEqual(['on', 'working', 'on']);
  });

  it('that several new emails should be picked up oldest first', async () => {
    // given
    const page = outlook([
      { convid: 'c3', subject: 'Third', unread: true },
      { convid: 'c2', subject: 'Second', unread: true },
    ]);
    const { pickup, settings, send } = setup();
    settings.setEnabled(true);

    // when
    pickup.resume();
    await settle();

    // then
    expect(page.clicked).toEqual(['c2', 'c3']);
    expect(send).toHaveBeenCalledTimes(2);
  });

  it('that an entry that was sent should not be sent again by the next scan', async () => {
    // given
    outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    const { pickup, settings, send, triggers } = setup();
    settings.setEnabled(true);
    pickup.resume();
    await settle();

    // when
    triggers.timer?.();
    await settle();

    // then
    expect(send).toHaveBeenCalledOnce();
  });

  it('that no permission should result into the status without opening an email', async () => {
    // given
    const page = outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    const { pickup, settings, statuses, send } = setup({ hasPermission: () => Promise.resolve(false) });
    settings.setEnabled(true);

    // when
    pickup.resume();
    await settle();

    // then
    expect(statuses).toEqual(['on', 'needs-permission']);
    expect(page.clicked).toEqual([]);
    expect(send).not.toHaveBeenCalled();
  });

  it('that a failing send should result into the status and stop the scan', async () => {
    // given
    const page = outlook([
      { convid: 'c3', subject: 'Third', unread: true },
      { convid: 'c2', subject: 'Second', unread: true },
    ]);
    const { pickup, settings, statuses, send } = setup();
    send.mockResolvedValue('failed');
    settings.setEnabled(true);

    // when
    pickup.resume();
    await settle();

    // then
    expect(send).toHaveBeenCalledOnce();
    expect(page.clicked).toEqual(['c2']);
    expect(statuses.at(-1)).toBe('needs-permission');
  });

  it('that an email that never appears should be given up after three attempts', async () => {
    // given
    const page = outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    page.body.remove();
    const { pickup, settings, send, triggers } = setup();
    settings.setEnabled(true);
    pickup.resume();

    // when
    for (let round = 0; round < 5; round++) {
      await settle();
      triggers.timer?.();
    }
    await settle();

    // then
    expect(send).not.toHaveBeenCalled();
    expect(page.clicked).toHaveLength(3);
  });

  it('that an entry that vanished from the list should count as an attempt', async () => {
    // given
    outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    const listed = document.querySelector('[data-convid="c2"]') as HTMLElement;
    const { pickup, settings, send } = setup({
      hasPermission: () => {
        listed.remove();
        return Promise.resolve(true);
      },
    });
    settings.setEnabled(true);

    // when
    pickup.resume();
    await settle();

    // then
    expect(send).not.toHaveBeenCalled();
  });

  it('that a reading pane without subject should not need the subject in the entry', async () => {
    // given
    const page = outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    page.subject.remove();
    const { pickup, settings, send } = setup();
    settings.setEnabled(true);

    // when
    pickup.resume();
    await settle();

    // then
    expect(send).toHaveBeenCalledOnce();
  });

  it('that typing should result into no email being opened', async () => {
    // given
    const page = outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    document.body.insertAdjacentHTML('beforeend', '<input id="reply">');
    document.getElementById('reply')?.focus();
    const { pickup, settings, send } = setup();
    settings.setEnabled(true);

    // when
    pickup.resume();
    await settle();

    // then
    expect(page.clicked).toEqual([]);
    expect(send).not.toHaveBeenCalled();
  });

  it('that a scan while another scan runs should not open anything twice', async () => {
    // given
    outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    const { pickup, settings, send, triggers } = setup();
    settings.setEnabled(true);

    // when
    pickup.resume();
    triggers.observer?.();
    triggers.timer?.();
    await settle();

    // then
    expect(send).toHaveBeenCalledOnce();
  });

  it('that switching off should stop the timer and the observer and no scan should follow', async () => {
    // given
    outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    const { pickup, statuses, send, stopTimer, stopObserving, triggers } = setup();
    pickup.enable();

    // when
    pickup.disable();
    triggers.timer?.();
    await settle();

    // then
    expect(stopTimer).toHaveBeenCalledOnce();
    expect(stopObserving).toHaveBeenCalledOnce();
    expect(pickup.isEnabled()).toBe(false);
    expect(statuses.at(-1)).toBe('off');
    expect(send).not.toHaveBeenCalled();
    pickup.disable();
  });

  it('that resuming with the switch off should do nothing', () => {
    // given
    outlook([]);
    const { pickup, statuses } = setup();

    // when
    pickup.resume();

    // then
    expect(statuses).toEqual([]);
  });

  it('that switching on twice should start the timer only once', () => {
    // given
    outlook([]);
    const every = vi.fn(() => vi.fn());
    const { pickup } = setup({ every });

    // when
    pickup.enable();
    pickup.enable();

    // then
    expect(every).toHaveBeenCalledOnce();
    expect(every).toHaveBeenCalledWith(SCAN_SECONDS, expect.any(Function));
  });

  it('that a page without list should be watched as a whole', () => {
    // given
    document.body.innerHTML = '<p>loading</p>';
    const observe = vi.fn(() => vi.fn());
    const { pickup } = setup({ observe });

    // when
    pickup.enable();

    // then
    expect(observe).toHaveBeenCalledWith(document.body, expect.any(Function));
  });

  it('that switching off while a scan runs should not show the status on again', async () => {
    // given
    outlook([{ convid: 'c2', subject: 'Second', unread: true }]);
    const holder: { pickup?: ReturnType<typeof setup>['pickup'] } = {};
    const send = vi.fn((): Promise<SendResult> => {
      holder.pickup?.disable();
      return Promise.resolve('sent');
    });
    const { pickup, settings, statuses } = setup({ send });
    holder.pickup = pickup;
    settings.setEnabled(true);

    // when
    pickup.resume();
    await settle();

    // then
    expect(send).toHaveBeenCalledOnce();
    expect(statuses.at(-1)).toBe('off');
  });
});
