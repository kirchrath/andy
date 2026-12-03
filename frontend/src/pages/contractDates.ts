/** A cancellation deadline is highlighted when it ends within this many days. */
export const DEADLINE_WARNING_DAYS = 30;
const DAY_MS = 24 * 60 * 60 * 1000;

/** True while the deadline is still ahead (today counts) and within the warning period. */
export function isDeadlineNear(deadline: string, now: Date): boolean {
  const end = new Date(deadline);
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  return end >= today && end.getTime() - now.getTime() <= DEADLINE_WARNING_DAYS * DAY_MS;
}

/** True when the deadline is over (before today). */
export function isDeadlinePassed(deadline: string, now: Date): boolean {
  return new Date(deadline) < new Date(now.getFullYear(), now.getMonth(), now.getDate());
}
