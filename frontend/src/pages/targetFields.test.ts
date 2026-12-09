import { describe, expect, it } from 'vitest';

import { isConsentTarget, targetKinds } from './targetFields';

describe('targetFields', () => {
  it.each([
    ['CALDAV', ['APPOINTMENT', 'TASK'], false],
    ['GOOGLE_CALENDAR', ['APPOINTMENT'], true],
    ['GOOGLE_TASKS', ['TASK'], true],
    ['MARKDOWN_GIT', ['NOTE'], false],
  ] as const)('that the type %s should result into its kinds and consent', (type, kinds, consent) => {
    expect(targetKinds(type)).toEqual(kinds);
    expect(isConsentTarget(type)).toBe(consent);
  });
});
