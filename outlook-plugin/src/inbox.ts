import { SELECTORS } from './selectors';

export interface ListItem {
  /** Tells the entry apart from others and changes with a new email of the same conversation. */
  id: string;
  element: HTMLElement;
  unread: boolean;
}

function first(root: ParentNode, candidates: readonly string[]): Element | undefined {
  for (const selector of candidates) {
    const element = root.querySelector(selector);
    if (element) {
      return element;
    }
  }
  return undefined;
}

/** The list of emails of the folder; undefined while Outlook shows none. */
export function listRoot(document: Document): Element | undefined {
  return first(document, SELECTORS.list);
}

function matchesAny(element: Element, candidates: readonly string[]): boolean {
  return candidates.some((selector) => element.matches(selector) || element.querySelector(selector) !== null);
}

function itemId(element: HTMLElement): string {
  const conversation = element.getAttribute('data-convid') ?? '';
  return `${conversation}|${element.textContent.replace(/\s+/g, ' ').trim()}`;
}

/** All entries of the list, newest first as Outlook shows them; none while there is no list. */
export function listItems(document: Document): ListItem[] {
  const root = listRoot(document);
  if (!root) {
    return [];
  }
  for (const selector of SELECTORS.listItem) {
    const elements = [...root.querySelectorAll<HTMLElement>(selector)];
    if (elements.length > 0) {
      return elements.map((element) => ({
        id: itemId(element),
        element,
        unread: matchesAny(element, SELECTORS.unread),
      }));
    }
  }
  return [];
}

/** The entry that is open in the reading pane. */
export function selectedItem(document: Document): HTMLElement | undefined {
  const root = listRoot(document);
  const selected = root ? first(root, SELECTORS.selected) : undefined;
  return selected instanceof HTMLElement ? selected : undefined;
}

/** Whether the user is typing, e.g. in a reply or the search box. */
export function isEditing(document: Document): boolean {
  const active = document.activeElement;
  return active !== null && SELECTORS.editing.some((selector) => active.matches(selector));
}
