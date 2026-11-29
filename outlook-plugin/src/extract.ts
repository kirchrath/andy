import type { OutlookMail } from './mail';
import { SELECTORS } from './selectors';

function first(root: ParentNode, candidates: readonly string[]): Element | undefined {
  for (const selector of candidates) {
    const element = root.querySelector(selector);
    if (element) {
      return element;
    }
  }
  return undefined;
}

function all(root: ParentNode, candidates: readonly string[]): Element[] {
  for (const selector of candidates) {
    const elements = [...root.querySelectorAll(selector)];
    if (elements.length > 0) {
      return elements;
    }
  }
  return [];
}

const label = (element: Element) => (element.getAttribute('title') ?? element.textContent).trim();

/** The text of an element as the reader sees it: line breaks of block elements count, scripts and styles do not. */
function visibleText(element: Element): string {
  const clone = element.cloneNode(true) as Element;
  clone.querySelectorAll('script, style').forEach((node) => {
    node.remove();
  });
  clone.querySelectorAll('br').forEach((node) => {
    node.replaceWith('\n');
  });
  clone.querySelectorAll('p, div, li, tr, blockquote').forEach((node) => {
    node.append('\n');
  });
  return clone.textContent.replace(/[ \t]+\n/g, '\n').replace(/\n{3,}/g, '\n\n');
}

function isoDate(element: Element | undefined): string | undefined {
  const value = element?.getAttribute('datetime');
  return value !== null && value !== undefined && /[+-]\d\d:\d\d$|Z$/.test(value) && !Number.isNaN(Date.parse(value))
    ? value
    : undefined;
}

/** Reads the email that is open in the reading pane; undefined if there is none (no body found). */
export function extractMail(document: Document): OutlookMail | undefined {
  const root = first(document, SELECTORS.pane) ?? document;
  const body = first(root, SELECTORS.body);
  if (!body) {
    return undefined;
  }
  const subject = first(root, SELECTORS.subject);
  const from = first(root, SELECTORS.from);
  const date = isoDate(first(root, SELECTORS.date));
  return {
    from: from ? label(from) : '',
    to: all(root, SELECTORS.to).map(label),
    subject: subject ? label(subject) : '',
    ...(date === undefined ? {} : { date }),
    attachments: all(root, SELECTORS.attachments).map(label),
    text: visibleText(body),
  };
}
