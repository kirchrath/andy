import { describe, expect, it } from 'vitest';

import { askSourcePath } from './navigation';

describe('askSourcePath', () => {
  it('that every kind of item should result into the page of its area', () => {
    // given
    const expected = {
      TASK: '/tasks/a%20b',
      NOTE: '/notes/a%20b',
      APPOINTMENT: '/calendar/a%20b',
      CONTRACT: '/finance/contracts/a%20b',
      INVOICE: '/finance/invoices/a%20b',
      PROJECT: '/projects/a%20b',
    } as const;

    // when
    const paths = Object.fromEntries(
      Object.keys(expected).map((kind) => [kind, askSourcePath(kind as keyof typeof expected, 'a b')]),
    );

    // then
    expect(paths).toEqual(expected);
  });
});
