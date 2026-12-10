import type { TargetKindDto, TargetTypeDto } from '../api';

export const TARGET_TYPES: readonly TargetTypeDto[] = ['CALDAV', 'GOOGLE_CALENDAR', 'GOOGLE_TASKS', 'MARKDOWN_GIT'];

/** The kinds of elements a type of target takes. */
export function targetKinds(type: TargetTypeDto): readonly [TargetKindDto, ...TargetKindDto[]] {
  switch (type) {
    case 'CALDAV':
      return ['APPOINTMENT', 'TASK', 'SHOPPING'];
    case 'GOOGLE_CALENDAR':
      return ['APPOINTMENT'];
    case 'GOOGLE_TASKS':
      return ['TASK', 'SHOPPING'];
    case 'MARKDOWN_GIT':
      return ['NOTE'];
  }
}

/** Whether access is allowed at the provider (no address, user name or password) instead of given by credentials. */
export function isConsentTarget(type: TargetTypeDto): boolean {
  return type === 'GOOGLE_CALENDAR' || type === 'GOOGLE_TASKS';
}
