import type { ReactNode } from 'react';
import { Link } from 'react-router';

import type { AskElementKindDto, AskSourceDto } from '../api';
import { alertPath, appointmentPath, notePath, projectPath, shoppingItemPath, taskPath } from '../navigation';

const MARKER = /\[src:([0-9a-fA-F-]{36})]/g;
const TAG_SEPARATOR = /[,\n]/;

export const ELEMENT_PATHS: Record<AskElementKindDto, (id: string) => string> = {
  TASK: taskPath,
  NOTE: notePath,
  APPOINTMENT: appointmentPath,
  ALERT: alertPath,
  SHOPPING_ITEM: shoppingItemPath,
  PROJECT: projectPath,
};

export function tagsOf(text: string): string[] {
  return text
    .split(TAG_SEPARATOR)
    .map((tag) => tag.trim())
    .filter((tag) => tag !== '');
}

/** The answer text without the source markers, e.g. to copy it. */
export function plainText(text: string): string {
  return text.replace(new RegExp(` *${MARKER.source}`, 'g'), '');
}

/** The answer text with the markers `[src:<id>]` of the cited elements turned into numbered links; unknown ones vanish. */
export function withSources(text: string, sources: readonly AskSourceDto[]): ReactNode[] {
  const parts: ReactNode[] = [];
  let last = 0;
  for (const match of text.matchAll(MARKER)) {
    parts.push(text.slice(last, match.index));
    const number = sources.findIndex((source) => source.id === match[1]) + 1;
    const source = sources[number - 1];
    if (source !== undefined) {
      parts.push(
        <Link
          key={match.index}
          className="ask-source-mark"
          to={ELEMENT_PATHS[source.kind](source.id)}
          title={source.title}
        >
          [{number}]
        </Link>,
      );
    }
    last = match.index + match[0].length;
  }
  parts.push(text.slice(last));
  return parts;
}
