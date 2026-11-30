import { extractMail } from './extract';
import { isEditing, listItems, listRoot, selectedItem, type ListItem } from './inbox';
import type { SendResult } from './send';
import type { Settings } from './settings';

export type PickupStatus = 'off' | 'on' | 'working' | 'needs-permission';

export const SCAN_SECONDS = 60;
const DEBOUNCE_MS = 1500;
const WAIT_MS = 500;
const WAIT_TRIES = 10;
const MAX_ATTEMPTS = 3;

export interface AutoPickupDependencies {
  document: Document;
  settings: Settings;
  /** Sends the email that is open in the reading pane. */
  send: () => Promise<SendResult>;
  /** Whether the directory can be written without asking the user. */
  hasPermission: () => Promise<boolean>;
  onStatus: (status: PickupStatus) => void;
  wait: (milliseconds: number) => Promise<void>;
  /** Calls the function every given seconds; returns the function that stops it. */
  every: (seconds: number, action: () => void) => () => void;
  /** Calls the function when the target changes; returns the function that stops watching. */
  observe: (target: Node, action: () => void) => () => void;
}

export interface AutoPickup {
  isEnabled(): boolean;
  /** Switches on: the emails that are unread now count as known, only newer ones are picked up. */
  enable(): void;
  disable(): void;
  /** Continues after the page was loaded with the switch on. */
  resume(): void;
}

/**
 * Picks up new emails of the folder while Outlook is open: unread entries that were not sent yet are opened one after
 * the other, read from the reading pane like the button does and sent; then the entry that was open before is open
 * again. Nothing is opened while the user is typing.
 */
export function createAutoPickup(dependencies: AutoPickupDependencies): AutoPickup {
  const { document, settings, send, hasPermission, onStatus, wait, every, observe } = dependencies;
  let stopTimer: (() => void) | undefined;
  let stopObserving: (() => void) | undefined;
  let scanning = false;
  let requested = false;
  const attempts = new Map<string, number>();

  const attemptsOf = (id: string) => attempts.get(id) ?? 0;

  async function openAndSend(id: string): Promise<SendResult> {
    const item = listItems(document).find((candidate) => candidate.id === id);
    if (!item) {
      return 'no-mail';
    }
    item.element.click();
    for (let tries = 0; tries < WAIT_TRIES; tries++) {
      await wait(WAIT_MS);
      const mail = extractMail(document);
      // The reading pane still shows the previous email until the subject of the opened entry appears.
      if (mail && (mail.subject === '' || item.element.textContent.includes(mail.subject))) {
        return send();
      }
    }
    return 'no-mail';
  }

  /** Whether all entries were handled; false when sending failed (the directory is not available any more). */
  async function pickUp(todo: ListItem[]): Promise<boolean> {
    const previous = selectedItem(document);
    let allowed = true;
    for (const item of todo) {
      const result = await openAndSend(item.id);
      if (result === 'sent') {
        settings.markSeen(item.id);
      } else if (result === 'no-mail') {
        attempts.set(item.id, attemptsOf(item.id) + 1);
      } else {
        onStatus('needs-permission');
        allowed = false;
        break;
      }
    }
    if (previous?.isConnected === true && selectedItem(document) !== previous) {
      previous.click();
    }
    return allowed;
  }

  async function scan(): Promise<void> {
    if (scanning || !settings.enabled() || isEditing(document)) {
      return;
    }
    const todo = listItems(document)
      .filter((item) => item.unread && !settings.isSeen(item.id) && attemptsOf(item.id) < MAX_ATTEMPTS)
      .reverse();
    if (todo.length === 0) {
      return;
    }
    scanning = true;
    try {
      if (!(await hasPermission())) {
        onStatus('needs-permission');
        return;
      }
      onStatus('working');
      const allowed = await pickUp(todo);
      if (allowed && settings.enabled()) {
        onStatus('on');
      }
    } finally {
      scanning = false;
    }
  }

  /** The list changes a lot (and by opening entries); one scan follows a quiet moment. */
  function requestScan(): void {
    if (requested) {
      return;
    }
    requested = true;
    void wait(DEBOUNCE_MS).then(() => {
      requested = false;
      return scan();
    });
  }

  function start(): void {
    stopTimer ??= every(SCAN_SECONDS, requestScan);
    stopObserving ??= observe(listRoot(document) ?? document.body, requestScan);
    onStatus('on');
    requestScan();
  }

  return {
    isEnabled: () => settings.enabled(),
    enable: () => {
      settings.markSeen(
        ...listItems(document)
          .filter((item) => item.unread)
          .map((item) => item.id),
      );
      settings.setEnabled(true);
      start();
    },
    disable: () => {
      settings.setEnabled(false);
      stopTimer?.();
      stopObserving?.();
      stopTimer = undefined;
      stopObserving = undefined;
      onStatus('off');
    },
    resume: () => {
      if (settings.enabled()) {
        start();
      }
    },
  };
}
