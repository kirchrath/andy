import type { PickupStatus } from './autoPickup';
import type { SendResult } from './send';

const MESSAGES: Record<SendResult, string> = {
  sent: 'An Andy gesendet',
  'no-mail': 'Keine geöffnete E-Mail gefunden',
  'no-permission': 'Andy darf das Verzeichnis nicht beschreiben',
  cancelled: 'Abgebrochen',
  failed: 'Senden an Andy fehlgeschlagen',
};

export const BUTTON_ID = 'andy-send-button';
const MESSAGE_SECONDS = 4;

/** A fixed button at the bottom right of Outlook that sends the open email; the result is shown on the button. */
export function addButton(document: Document, send: () => Promise<SendResult>): HTMLButtonElement {
  document.getElementById(BUTTON_ID)?.remove();
  const button = document.createElement('button');
  button.id = BUTTON_ID;
  button.type = 'button';
  button.textContent = 'An Andy';
  Object.assign(button.style, {
    position: 'fixed',
    right: '16px',
    bottom: '16px',
    zIndex: '2147483647',
    padding: '8px 16px',
    border: 'none',
    borderRadius: '8px',
    background: '#3b5bdb',
    color: '#fff',
    font: '600 14px system-ui, sans-serif',
    cursor: 'pointer',
    boxShadow: '0 2px 8px rgba(0, 0, 0, 0.3)',
  });
  button.addEventListener('click', () => {
    button.disabled = true;
    void send().then((result) => {
      button.textContent = MESSAGES[result];
      button.disabled = false;
      setTimeout(() => {
        button.textContent = 'An Andy';
      }, MESSAGE_SECONDS * 1000);
    });
  });
  document.body.append(button);
  return button;
}

export const TOGGLE_ID = 'andy-auto-toggle';

const STATUS_LABELS: Record<PickupStatus, string> = {
  off: 'Auto: aus',
  on: 'Auto: an',
  working: 'Auto: holt ab …',
  'needs-permission': 'Auto: „An Andy“ klicken',
};

export interface AutoToggle {
  setStatus(status: PickupStatus): void;
}

/** A small switch above the button that turns the automatic pickup of new emails on and off. */
export function addToggle(document: Document, onToggle: () => void, initial: PickupStatus): AutoToggle {
  document.getElementById(TOGGLE_ID)?.remove();
  const toggle = document.createElement('button');
  toggle.id = TOGGLE_ID;
  toggle.type = 'button';
  Object.assign(toggle.style, {
    position: 'fixed',
    right: '16px',
    bottom: '60px',
    zIndex: '2147483647',
    padding: '4px 12px',
    border: '1px solid #3b5bdb',
    borderRadius: '8px',
    background: '#fff',
    color: '#3b5bdb',
    font: '600 12px system-ui, sans-serif',
    cursor: 'pointer',
  });
  const setStatus = (status: PickupStatus) => {
    toggle.textContent = STATUS_LABELS[status];
    toggle.setAttribute('aria-pressed', String(status !== 'off'));
  };
  setStatus(initial);
  toggle.addEventListener('click', onToggle);
  document.body.append(toggle);
  return { setStatus };
}
